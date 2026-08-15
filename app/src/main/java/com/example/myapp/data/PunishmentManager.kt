package com.example.myapp.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.myapp.receiver.PunishmentReceiver

/**
 * 使用情况同步流程的门面：定时补齐手机与电脑记录。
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
