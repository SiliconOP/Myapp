package com.example.myapp.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.myapp.receiver.PunishmentReceiver
import java.util.Calendar

/**
 * 娱乐限制流程的门面：定时补齐手机与电脑记录，并为无障碍服务提供限制判断。
 */
object PunishmentManager {

    const val ACTION_CHECK_SYNC = "com.example.myapp.PUNISHMENT_CHECK_SYNC"
    private const val SYNC_INTERVAL_MS = 30 * 60 * 1000L

    private var usageStore: UsageStore? = null

    fun init(context: Context) {
        ensureLoaded(context)
        scheduleSync(context)
        Thread {
            ensurePhoneRecord(context)
            ensureComputerRecord(context)
        }.start()
    }

    private fun ensureLoaded(context: Context) {
        if (usageStore == null) usageStore = UsageStore(context)
    }

    fun dailyAllowance(): Int = PunishmentConfig.BASE_ALLOWANCE_MINUTES

    /** 某天是否已用尽额度（该天记录娱乐合计 >= 3 小时） */
    fun isRestrictionActiveOnDate(context: Context, date: String): Boolean {
        if (date == PunishmentDate.today() && pastRestrictionCutoff()) return false
        ensureLoaded(context)
        val ent = usageStore!!.loadRecords(date)
            .filter { it.device == "phone" || it.device == "computer" }
            .sumOf { it.entertainmentMinutes }
        return ent >= PunishmentConfig.BASE_ALLOWANCE_MINUTES
    }

    /** 无障碍服务用：当天娱乐合计（手机实时 + 电脑记录）>= 3 小时，且包名在受限名单 */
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
        val computerEnt = records.filter { it.device == "computer" }
            .sumOf { it.entertainmentMinutes }
        return phoneEnt + computerEnt >= PunishmentConfig.BASE_ALLOWANCE_MINUTES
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

    /** 若今天还没有手机记录，尝试用 UsageStatsManager 自动读取补上 */
    fun ensurePhoneRecord(context: Context) {
        ensureLoaded(context)
        val today = PunishmentDate.today()
        if (usageStore!!.loadRecords(today).none { it.device == "phone" }) {
            UsageCollector.collectToday(context)
        }
    }

    /** 若今天还没有电脑记录，尝试从 GitHub 拉取电脑 JSON 并解析保存 */
    fun ensureComputerRecord(context: Context) {
        ensureLoaded(context)
        val today = PunishmentDate.today()
        if (usageStore!!.loadRecords(today).none { it.device == "computer" }) {
            ComputerSync.syncToday(context)
        }
    }

    /** 每 30 分钟尝试补齐当天尚未生成的手机和电脑记录。 */
    fun scheduleSync(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context,
            ACTION_CHECK_SYNC.hashCode(),
            Intent(context, PunishmentReceiver::class.java).setAction(ACTION_CHECK_SYNC),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
        am.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + SYNC_INTERVAL_MS,
            SYNC_INTERVAL_MS,
            pi
        )
    }
}
