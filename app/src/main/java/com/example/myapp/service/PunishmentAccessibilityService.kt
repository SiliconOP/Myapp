package com.example.myapp.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.example.myapp.R
import com.example.myapp.data.RestrictionPhase
import com.example.myapp.data.RestrictionStore

/**
 * 用系统返回键阻止处于“受限”或“等待中”的应用停留在前台。
 * 申请与计时由 RestrictionStore 持久化，因此服务重连或设备重启不会绕过限制。
 */
class PunishmentAccessibilityService : AccessibilityService() {

    companion object {
        private const val PRESS_INTERVAL_MS = 250L
        private const val EXPIRY_CHECK_DELAY_MS = 500L
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: RestrictionStore
    private var foregroundPackage: String? = null
    private var blockingPackage: String? = null
    private var expiryPackage: String? = null

    private val backPresser = object : Runnable {
        override fun run() {
            val pkg = blockingPackage ?: return
            if (currentForegroundPackage() != pkg) {
                stopBlocking()
                return
            }
            val status = store.status(pkg)
            if (status == null || status.phase == RestrictionPhase.OPEN || status.phase == RestrictionPhase.UNLOCKED) {
                stopBlocking()
                if (status?.phase == RestrictionPhase.OPEN || status?.phase == RestrictionPhase.UNLOCKED) {
                    scheduleExpiry(pkg)
                }
                return
            }
            performGlobalAction(GLOBAL_ACTION_BACK)
            handler.postDelayed(this, PRESS_INTERVAL_MS)
        }
    }

    private val expiryChecker = object : Runnable {
        override fun run() {
            val pkg = expiryPackage ?: return
            val status = store.status(pkg)
            if (status?.phase == RestrictionPhase.OPEN || status?.phase == RestrictionPhase.UNLOCKED) {
                handler.postDelayed(this, status.remainingMs.coerceAtLeast(EXPIRY_CHECK_DELAY_MS))
                return
            }
            expiryPackage = null
            if (currentForegroundPackage() == pkg &&
                (status?.phase == RestrictionPhase.RESTRICTED || status?.phase == RestrictionPhase.WAITING)
            ) {
                startBlocking(pkg)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = RestrictionStore(this)
        store.clearExpired()
        handler.removeCallbacksAndMessages(null)
        foregroundPackage = null
        blockingPackage = null
        expiryPackage = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        foregroundPackage = pkg
        if (blockingPackage != null && blockingPackage != pkg) stopBlocking()

        when (store.status(pkg)?.phase) {
            RestrictionPhase.RESTRICTED, RestrictionPhase.WAITING -> startBlocking(pkg)
            RestrictionPhase.OPEN -> {
                stopBlocking()
                scheduleExpiry(pkg)
            }
            RestrictionPhase.UNLOCKED -> {
                stopBlocking()
                scheduleExpiry(pkg)
            }
            null -> Unit
        }
    }

    private fun currentForegroundPackage(): String? =
        rootInActiveWindow?.packageName?.toString() ?: foregroundPackage

    private fun startBlocking(pkg: String) {
        if (blockingPackage == pkg) return
        stopBlocking()
        blockingPackage = pkg
        expiryPackage = null
        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed(backPresser, PRESS_INTERVAL_MS)
        Toast.makeText(this, R.string.restriction_block_toast, Toast.LENGTH_SHORT).show()
    }

    private fun stopBlocking() {
        blockingPackage = null
        handler.removeCallbacks(backPresser)
    }

    private fun scheduleExpiry(pkg: String) {
        val status = store.status(pkg) ?: return
        if (status.phase != RestrictionPhase.OPEN && status.phase != RestrictionPhase.UNLOCKED) return
        expiryPackage = pkg
        handler.removeCallbacks(expiryChecker)
        handler.postDelayed(expiryChecker, status.remainingMs.coerceAtLeast(EXPIRY_CHECK_DELAY_MS))
    }

    override fun onInterrupt() {
        stopServiceWork()
    }

    override fun onDestroy() {
        stopServiceWork()
        super.onDestroy()
    }

    private fun stopServiceWork() {
        blockingPackage = null
        expiryPackage = null
        handler.removeCallbacksAndMessages(null)
    }
}
