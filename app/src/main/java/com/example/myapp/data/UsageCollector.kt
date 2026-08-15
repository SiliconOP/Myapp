package com.example.myapp.data

import android.app.AppOpsManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 手机端自动读取：用系统 UsageStatsManager 读取各应用当天前台时长，
 * 生成手机使用记录（替代截图上传）。
 */
object UsageCollector {

    private const val TAG = "UsageCollector"

    /** 是否已获得"使用情况访问权限"（PACKAGE_USAGE_STATS） */
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** 读取某天各应用的前台时长，返回 (应用名, 分钟) 列表（按时长降序） */
    fun readDayUsage(context: Context, date: String): List<Pair<String, Int>> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val parsed = fmt.parse(date) ?: return emptyList()
        cal.time = parsed
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val end = cal.timeInMillis

        val stats: List<UsageStats> = try {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
        } catch (e: Exception) {
            Log.e(TAG, "读取使用情况失败", e)
            return emptyList()
        }

        return stats
            .filter { it.totalTimeInForeground > 0 }
            .map { s ->
                appLabel(context, s.packageName) to (s.totalTimeInForeground / 60_000L).toInt()
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
    }

    private fun appLabel(context: Context, packageName: String): String {
        return try {
            val pm = context.packageManager
            val label = pm.getApplicationLabel(
                pm.getApplicationInfo(packageName, 0)
            ).toString()
            if (label.isBlank()) packageName else label
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    /** 读取并保存今天的手机使用记录，返回是否成功 */
    fun collectToday(context: Context): Boolean {
        if (!hasUsageAccess(context)) return false
        val date = PunishmentDate.today()
        val entries = readDayUsage(context, date)
        if (entries.isEmpty()) return false

        val entertainment = entries
            .filter { PunishmentConfig.isEntertainment(it.first, "phone") }
            .sumOf { it.second }
        val total = entries.sumOf { it.second }
        val record = UsageRecord(
            date = date,
            device = "phone",
            deviceName = "手机",
            totalMinutes = total,
            categoriesSum = total,
            categories = entries,
            pageType = "usage_stats",
            notes = "自动读取（UsageStatsManager）",
            entertainmentMinutes = entertainment,
            dailyLimit = PunishmentConfig.BASE_ALLOWANCE_MINUTES,
            tolerance = 0,
            overrun = maxOf(0, entertainment - PunishmentConfig.BASE_ALLOWANCE_MINUTES),
            generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        )
        return UsageStore(context).saveRecord(record)
    }
}
