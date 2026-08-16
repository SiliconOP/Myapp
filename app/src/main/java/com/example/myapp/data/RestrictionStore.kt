package com.example.myapp.data

import android.content.Context
import org.json.JSONObject

/** 受限应用与申请时间的本地持久化。 */
class RestrictionStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFERENCES_NAME = "restriction_prefs"
        private const val KEY_SELECTED_PACKAGES = "selected_packages"
        private const val KEY_SESSIONS = "sessions"
        private const val KEY_WAIT_UNTIL = "wait_until"
        private const val KEY_OPEN_UNTIL = "open_until"
        private const val KEY_DURATION_MINUTES = "duration_minutes"
    }

    @Synchronized
    fun selectedPackages(): Set<String> {
        val stored = preferences.getStringSet(KEY_SELECTED_PACKAGES, emptySet()).orEmpty().toSet()
        val mandatory = RestrictionConfig.MANDATORY_PACKAGES
        if (!stored.containsAll(mandatory)) {
            preferences.edit().putStringSet(KEY_SELECTED_PACKAGES, stored + mandatory).apply()
        }
        return stored + mandatory
    }

    /** 等待或开放中的应用保持选中，避免通过取消选择绕过当前申请。 */
    @Synchronized
    fun updateSelectedPackages(requested: Set<String>, nowEpochMs: Long = now()): Set<String> {
        val locked = selectedPackages().filterTo(mutableSetOf()) { packageName ->
            val phase = status(packageName, nowEpochMs)?.phase
            phase == RestrictionPhase.WAITING || phase == RestrictionPhase.OPEN
        }
        val finalSelection = requested + locked + RestrictionConfig.MANDATORY_PACKAGES
        preferences.edit().putStringSet(KEY_SELECTED_PACKAGES, finalSelection).commit()
        return finalSelection
    }

    @Synchronized
    fun session(packageName: String): RestrictionSession? {
        val item = readSessions().optJSONObject(packageName) ?: return null
        return try {
            RestrictionSession(
                waitUntilEpochMs = item.getLong(KEY_WAIT_UNTIL),
                openUntilEpochMs = item.getLong(KEY_OPEN_UNTIL),
                durationMinutes = item.getInt(KEY_DURATION_MINUTES)
            )
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun status(packageName: String, nowEpochMs: Long = now()): RestrictionStatus? =
        RestrictionStateMachine.status(
            selected = packageName in selectedPackages(),
            session = session(packageName),
            nowEpochMs = nowEpochMs
        )

    @Synchronized
    fun requestOpen(
        packageName: String,
        durationMinutes: Int,
        submittedAtEpochMs: Long = now()
    ): RequestResult {
        if (packageName !in selectedPackages()) return RequestResult.NOT_SELECTED
        if (durationMinutes !in RestrictionConfig.OPEN_DURATION_OPTIONS_MINUTES) {
            return RequestResult.INVALID_DURATION
        }
        val current = status(packageName, submittedAtEpochMs)
        if (current?.phase == RestrictionPhase.WAITING || current?.phase == RestrictionPhase.OPEN) {
            return RequestResult.ALREADY_ACTIVE
        }
        val waitUntil = submittedAtEpochMs + RestrictionConfig.WAIT_DURATION_MS
        val openUntil = waitUntil + durationMinutes * 60 * 1000L
        val sessions = readSessions()
        sessions.put(packageName, JSONObject().apply {
            put(KEY_WAIT_UNTIL, waitUntil)
            put(KEY_OPEN_UNTIL, openUntil)
            put(KEY_DURATION_MINUTES, durationMinutes)
        })
        preferences.edit().putString(KEY_SESSIONS, sessions.toString()).commit()
        return RequestResult.STARTED
    }

    @Synchronized
    fun clearExpired(nowEpochMs: Long = now()) {
        val sessions = readSessions()
        val iterator = sessions.keys()
        val expired = mutableListOf<String>()
        while (iterator.hasNext()) {
            val packageName = iterator.next()
            val item = sessions.optJSONObject(packageName)
            if (item == null || item.optLong(KEY_OPEN_UNTIL, 0L) <= nowEpochMs) {
                expired.add(packageName)
            }
        }
        if (expired.isNotEmpty()) {
            expired.forEach(sessions::remove)
            preferences.edit().putString(KEY_SESSIONS, sessions.toString()).commit()
        }
    }

    private fun readSessions(): JSONObject = try {
        JSONObject(preferences.getString(KEY_SESSIONS, "{}").orEmpty())
    } catch (_: Exception) {
        JSONObject()
    }

    private fun now(): Long = System.currentTimeMillis()
}
