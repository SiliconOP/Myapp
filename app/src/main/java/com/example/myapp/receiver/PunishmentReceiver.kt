package com.example.myapp.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.myapp.data.PunishmentManager
import com.example.myapp.service.UsageMonitorService

/**
 * 处理使用情况定时补齐，以及开机后的任务重排。
 */
class PunishmentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            PunishmentManager.ACTION_CHECK_SYNC -> {
                val pendingResult = goAsync()
                Thread {
                    try {
                        PunishmentManager.ensurePhoneRecord(context)
                        PunishmentManager.ensureComputerRecord(context)
                    } finally {
                        pendingResult.finish()
                    }
                }.start()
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
