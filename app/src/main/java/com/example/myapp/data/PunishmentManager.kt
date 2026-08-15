package com.example.myapp.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.myapp.R
import com.example.myapp.receiver.PunishmentReceiver
import java.util.Calendar

/**
 * 娱乐惩罚流程的门面：
 * - 每 30 分钟自动读取手机（系统使用情况）与电脑（GitHub）使用结果；
 * - 打开 App 时立即读取一次并补结算；
 * - 当天娱乐达到 3 小时即进入娱乐限制（无障碍服务动态判断）。
 */
object PunishmentManager {

    const val ACTION_CHECK_20_30 = "com.example.myapp.PUNISHMENT_CHECK_20_30"
    const val ACTION_CHECK_21_00 = "com.example.myapp.PUNISHMENT_CHECK_21_00"
    const val ACTION_CHECK_SYNC = "com.example.myapp.PUNISHMENT_CHECK_SYNC"
    private const val SYNC_INTERVAL_MS = 30 * 60 * 1000L
    private const val CHANNEL_ID = "oathos_punishment"

    private var store: PunishmentStore? = null
    private var state: PunishmentState? = null
    private var usageStore: UsageStore? = null

    fun init(context: Context) {
        ensureLoaded(context)
        createChannel(context)
        cancelAlarms(context) // 清理旧的 20:30/21:00 定时
        scheduleSync(context) // 每 30 分钟自动读取手机+电脑
        // 结算与首次读取放到后台线程，避免网络操作阻塞主线程导致崩溃
        Thread {
            catchUpSettlement(context)
            ensurePhoneRecord(context)
            ensureComputerRecord(context)
        }.start()
    }

    private fun ensureLoaded(context: Context) {
        if (store == null) store = PunishmentStore(context)
        if (usageStore == null) usageStore = UsageStore(context)
        if (state == null) state = store!!.load()
    }

    /** 某一天的娱乐时长（三端合计）；当天没有记录返回 null */
    fun dailyEntertainment(context: Context, date: String): Int? {
        ensureLoaded(context)
        val records = usageStore!!.loadRecords(date)
        if (records.isEmpty()) return null
        return records.sumOf { it.entertainmentMinutes }
    }

    fun allowanceForDate(context: Context, date: String): Int {
        ensureLoaded(context)
        return state!!.allowanceFor(date)
    }

    /** 某天是否已用尽额度（该天记录娱乐合计 >= 3 小时） */
    fun isRestrictionActiveOnDate(context: Context, date: String): Boolean {
        if (date == PunishmentDate.today() && pastRestrictionCutoff()) return false
        ensureLoaded(context)
        val ent = usageStore!!.loadRecords(date).sumOf { it.entertainmentMinutes }
        return ent >= PunishmentConfig.BASE_ALLOWANCE_MINUTES
    }

    /** 无障碍服务用：当天娱乐合计（手机实时 + 其他设备记录）>= 3 小时，且包名在受限名单 */
    fun isRestrictionActive(context: Context, packageName: String): Boolean {
        if (pastRestrictionCutoff()) return false
        if (packageName !in PunishmentConfig.RESTRICTED_PACKAGES) return false
        ensureLoaded(context)
        val today = PunishmentDate.today()
        val records = usageStore!!.loadRecords(today)
        val phoneEnt = if (UsageCollector.hasUsageAccess(context)) {
            UsageCollector.readDayUsage(context, today)
                .filter { PunishmentConfig.isEntertainment(it.first, "phone") }
                .sumOf { it.second }
        } else {
            records.filter { it.device == "phone" }.sumOf { it.entertainmentMinutes }
        }
        val otherEnt = records.filter { it.device != "phone" }.sumOf { it.entertainmentMinutes }
        return phoneEnt + otherEnt >= PunishmentConfig.BASE_ALLOWANCE_MINUTES
    }

    /** 是否已过 20:30（之后解除所有娱乐限制） */
    private fun pastRestrictionCutoff(): Boolean {
        val now = Calendar.getInstance()
        val cutoff = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, PunishmentConfig.RESTRICTION_END_HOUR)
            set(Calendar.MINUTE, PunishmentConfig.RESTRICTION_END_MINUTE)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return now.after(cutoff)
    }

    /** 补结算：从最早需要结算的日期到今天（避免惩罚 App 安装前的日期） */
    fun catchUpSettlement(context: Context) {
        ensureLoaded(context)
        val today = PunishmentDate.today()
        val lastSettled = state!!.settlements.keys.maxOrNull()
        val firstRecord = usageStore!!.availableDates().minOrNull()
        val start = listOfNotNull(
            lastSettled?.let { PunishmentDate.addDays(it, 1) },
            firstRecord
        ).maxOrNull() ?: today
        var cursor = if (start > today) today else start

        val now = Calendar.getInstance()
        val cutoff = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        var changed = false
        while (cursor <= today) {
            if (!state!!.settlements.containsKey(cursor)) {
                val actual = dailyEntertainment(context, cursor)
                val shouldSettle = actual != null || cursor < today || now.after(cutoff)
                if (shouldSettle) {
                    PunishmentEngine.settle(cursor, actual, state!!)
                    changed = true
                }
            }
            cursor = PunishmentDate.addDays(cursor, 1)
        }
        if (changed) store!!.save(state!!)
    }

    /** 当天数据到达后立即结算（例如 21:00 前上传了截图） */
    fun refreshToday(context: Context) {
        ensureLoaded(context)
        val today = PunishmentDate.today()
        val actual = dailyEntertainment(context, today)
        if (actual != null && !state!!.settlements.containsKey(today)) {
            PunishmentEngine.settle(today, actual, state!!)
            store!!.save(state!!)
        }
    }

    /** 若今天还没有手机记录，尝试用 UsageStatsManager 自动读取补上 */
    fun ensurePhoneRecord(context: Context) {
        ensureLoaded(context)
        val today = PunishmentDate.today()
        if (usageStore!!.loadRecords(today).none { it.device == "phone" }) {
            UsageCollector.collectToday(context)
        }
    }

    /** 若今天还没有电脑记录，尝试从 GitHub 拉取电脑 JSON 并总结保存 */
    fun ensureComputerRecord(context: Context) {
        ensureLoaded(context)
        val today = PunishmentDate.today()
        if (usageStore!!.loadRecords(today).none { it.device == "computer" }) {
            ComputerSync.syncToday(context)
        }
    }

    // ---------- 提醒与通知 ----------

    fun notifyReminder(context: Context) {
        showNotification(context, "娱乐时长提醒", "今天还没有娱乐时长统计，请在 21:00 前提交。")
    }

    fun notifySettlementResult(context: Context, date: String) {
        val allowance = allowanceForDate(context, date)
        val actual = dailyEntertainment(context, date)
        val text = when {
            actual == null ->
                "今天没有收到娱乐数据。"
            actual >= allowance ->
                "今日娱乐已用尽额度（$actual 分钟），已进入娱乐限制。"
            else ->
                "今日额度正常（$actual / $allowance 分钟）。"
        }
        showNotification(context, "今日娱乐结算", text)
    }

    private fun showNotification(context: Context, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_usage)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .build()
        nm.notify((title + text).hashCode(), notification)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "娱乐惩罚提醒",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    // ---------- 定时检测 ----------

    /** 取消所有定时闹钟（不需要闹钟；自动结算/同步改为打开 App 时执行） */
    fun cancelAlarms(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        listOf(ACTION_CHECK_SYNC, ACTION_CHECK_20_30, ACTION_CHECK_21_00).forEach { action ->
            val pi = PendingIntent.getBroadcast(
                context,
                action.hashCode(),
                Intent(context, PunishmentReceiver::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.cancel(pi)
            pi.cancel()
        }
    }

    /** 每 30 分钟自动读取一次手机和电脑使用结果 */
    fun scheduleSync(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context,
            ACTION_CHECK_SYNC.hashCode(),
            Intent(context, PunishmentReceiver::class.java).setAction(ACTION_CHECK_SYNC),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + SYNC_INTERVAL_MS,
            SYNC_INTERVAL_MS,
            pi
        )
    }
}
