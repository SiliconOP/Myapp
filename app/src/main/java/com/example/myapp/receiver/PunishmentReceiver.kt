package com.example.myapp.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.myapp.data.PunishmentDate
import com.example.myapp.data.PunishmentManager
import com.example.myapp.service.UsageMonitorService

/**
 * 处理每日 20:30 / 21:00 的检测闹钟，以及开机后的闹钟重排。
 */
class PunishmentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            PunishmentManager.ACTION_CHECK_SYNC -> {
                // 每 30 分钟刷新记录（后台线程，避免网络操作在主线程崩溃）
                Thread {
                    PunishmentManager.ensurePhoneRecord(context)
                    PunishmentManager.ensureComputerRecord(context)
                }.start()
            }
            PunishmentManager.ACTION_CHECK_20_30 -> {
                PunishmentManager.init(context)
                // 自动读取手机使用情况（若已授权且今天还没记录）
                PunishmentManager.ensurePhoneRecord(context)
                // 自动从 GitHub 拉取电脑数据
                PunishmentManager.ensureComputerRecord(context)
                val actual = PunishmentManager.dailyEntertainment(context, PunishmentDate.today())
                if (actual == null) {
                    PunishmentManager.notifyReminder(context)
                }
            }
            PunishmentManager.ACTION_CHECK_21_00 -> {
                PunishmentManager.init(context)
                PunishmentManager.ensurePhoneRecord(context)
                PunishmentManager.ensureComputerRecord(context)
                PunishmentManager.catchUpSettlement(context)
                PunishmentManager.notifySettlementResult(context, PunishmentDate.today())
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                PunishmentManager.init(context)
                // 开机后拉起常驻服务
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, UsageMonitorService::class.java)
                )
            }
        }
    }
}
