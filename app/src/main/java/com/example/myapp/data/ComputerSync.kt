package com.example.myapp.data

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.round

/**
 * 电脑数据 GitHub 同步：从 GitHub 仓库下载当天 windows JSON，
 * 直接解析成使用记录（免服务器中转，不调用大模型）。
 */
object ComputerSync {

    private const val TAG = "ComputerSync"
    private const val PREFS_NAME = "usage_prefs"
    private const val PREF_GH_OWNER = "github_owner"
    private const val PREF_GH_REPO = "github_repo"
    private const val PREF_GH_TOKEN = "github_token"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, 0)

    fun hasGithubConfig(context: Context): Boolean {
        val p = prefs(context)
        return p.getString(PREF_GH_OWNER, "").orEmpty().isNotBlank() &&
            p.getString(PREF_GH_REPO, "").orEmpty().isNotBlank()
    }

    fun saveGithubConfig(context: Context, owner: String, repo: String, token: String) {
        prefs(context).edit()
            .putString(PREF_GH_OWNER, owner.trim())
            .putString(PREF_GH_REPO, repo.trim())
            .putString(PREF_GH_TOKEN, token.trim())
            .apply()
    }

    /** 从 GitHub 下载某天的电脑 JSON 原文 */
    fun downloadJson(context: Context, date: String): String? {
        if (!hasGithubConfig(context)) return null
        val p = prefs(context)
        val owner = p.getString(PREF_GH_OWNER, "").orEmpty()
        val repo = p.getString(PREF_GH_REPO, "").orEmpty()
        val token = p.getString(PREF_GH_TOKEN, "").orEmpty()
        val path = "data/windows/windows-$date.json"
        val url = "https://api.github.com/repos/$owner/$repo/contents/$path"

        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("Accept", "application/vnd.github.raw")
        if (token.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $token")
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                Log.e(TAG, "GitHub 下载失败 HTTP ${conn.responseCode}")
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    /** 直接解析采集器 JSON（apps: {名称: {seconds}}）并保存为电脑记录 */
    fun parseCollectorJson(context: Context, jsonText: String, date: String): Boolean {
        val categories = mutableListOf<Pair<String, Int>>()
        try {
            val root = JSONObject(jsonText)
            val apps = root.optJSONObject("apps") ?: return false
            val keys = apps.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val app = apps.optJSONObject(name) ?: continue
                val minutes = round(app.optDouble("seconds", 0.0) / 60.0).toInt()
                if (minutes > 0) categories.add(name to minutes)
            }
        } catch (e: Exception) {
            Log.e(TAG, "解析采集器 JSON 失败", e)
            return false
        }
        if (categories.isEmpty()) return false

        val total = categories.sumOf { it.second }
        val entertainment = categories
            .filter { PunishmentConfig.isEntertainment(it.first, "computer") }
            .sumOf { it.second }
        val record = UsageRecord(
            date = date,
            device = "computer",
            deviceName = "电脑",
            totalMinutes = total,
            categoriesSum = categories.sumOf { it.second },
            categories = categories.sortedByDescending { it.second },
            pageType = "computer",
            notes = "GitHub 自动同步（直接解析）",
            entertainmentMinutes = entertainment,
            dailyLimit = PunishmentConfig.BASE_ALLOWANCE_MINUTES,
            tolerance = 0,
            overrun = maxOf(0, entertainment - PunishmentConfig.BASE_ALLOWANCE_MINUTES),
            generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        )
        return UsageStore(context).saveRecord(record)
    }

    /** 一键同步：下载当天 JSON -> 总结 -> 保存，返回是否成功 */
    fun syncToday(context: Context): Boolean {
        val date = PunishmentDate.today()
        val jsonText = downloadJson(context, date) ?: return false
        return parseCollectorJson(context, jsonText, date)
    }
}
