package com.example.myapp.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 手机端自动读取：用系统 UsageStatsManager 读取各应用当天前台时长，
 * 生成当天的手机使用记录。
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

    /** 读取某天各应用的前台时长，返回 (应用名, 分钟) 列表（按时长降序）。 */
    fun readDayUsage(context: Context, date: String): List<Pair<String, Int>> {
        return readDayUsageEntries(context, date).orEmpty()
            .map { it.label to it.minutes }
            .sortedByDescending { it.second }
    }

    private data class AppUsage(
        val packageName: String,
        val label: String,
        val minutes: Int
    )

    /** 使用事件流计算当天时长；返回 null 表示查询失败，空列表表示确实没有使用。 */
    private fun readDayUsageEntries(context: Context, date: String): List<AppUsage>? {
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
        val nextDay = cal.apply { add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
        val end = minOf(System.currentTimeMillis(), nextDay)
        if (end <= start) return emptyList()

        val events = try {
            val usageEvents = usm.queryEvents(start, end)
            val event = android.app.usage.UsageEvents.Event()
            val points = mutableListOf<UsageTimelineEvent>()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val packageName = event.packageName ?: continue
                when (event.eventType) {
                    foregroundEventType(), moveToForegroundEventType() ->
                        points += UsageTimelineEvent(packageName, event.timeStamp, foreground = true)
                    backgroundEventType(), moveToBackgroundEventType() ->
                        points += UsageTimelineEvent(packageName, event.timeStamp, foreground = false)
                }
            }
            points
        } catch (e: Exception) {
            Log.e(TAG, "读取使用事件失败", e)
            return null
        }

        if (events.isEmpty()) {
            return queryStatsFallback(context, usm, start, end)
        }

        val durations = UsageDurationCalculator.aggregate(events, start, end)
        if (durations.isEmpty()) return queryStatsFallback(context, usm, start, end)
        return durations.mapNotNull { (packageName, durationMs) ->
            val minutes = (durationMs / 60_000L).toInt()
            if (minutes <= 0) return@mapNotNull null
            AppUsage(packageName, appLabel(context, packageName), minutes)
        }.sortedByDescending { it.minutes }
    }

    /** 某些 ROM 不提供事件流时保留汇总查询作为降级路径。 */
    private fun queryStatsFallback(
        context: Context,
        usageStatsManager: UsageStatsManager,
        start: Long,
        end: Long
    ): List<AppUsage> {
        val stats = try {
            usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_BEST, start, end)
        } catch (e: Exception) {
            Log.e(TAG, "读取使用汇总失败", e)
            return emptyList()
        }
        return stats.mapNotNull { stat ->
            val minutes = (stat.totalTimeInForeground / 60_000L).toInt()
            if (minutes <= 0) null
            else AppUsage(stat.packageName, appLabel(context, stat.packageName), minutes)
        }.sortedByDescending { it.minutes }
    }

    private fun foregroundEventType(): Int =
        if (Build.VERSION.SDK_INT >= 29) android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED
        else android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND

    private fun backgroundEventType(): Int =
        if (Build.VERSION.SDK_INT >= 29) android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED
        else android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND

    private fun moveToForegroundEventType(): Int = android.app.usage.UsageEvents.Event.MOVE_TO_FOREGROUND

    private fun moveToBackgroundEventType(): Int = android.app.usage.UsageEvents.Event.MOVE_TO_BACKGROUND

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
        val entries = readDayUsageEntries(context, date) ?: return false

        val entertainment = entries
            .filter { PunishmentConfig.isEntertainment(it.packageName, "phone") || PunishmentConfig.isEntertainment(it.label, "phone") }
            .sumOf { it.minutes }
        val total = entries.sumOf { it.minutes }
        val record = UsageRecord(
            date = date,
            device = "phone",
            totalMinutes = total,
            categories = entries.map { it.label to it.minutes },
            entertainmentMinutes = entertainment
        )
        return UsageStore(context).saveRecord(record)
    }
}
