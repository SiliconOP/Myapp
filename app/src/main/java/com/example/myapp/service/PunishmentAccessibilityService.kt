package com.example.myapp.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.example.myapp.R
import com.example.myapp.data.PunishmentManager

/**
 * 娱乐触底惩罚的无障碍服务：
 * 当受限应用（哔哩哔哩/小红书）进入前台、且当天处于限制状态时，
 * 连续频繁按返回键，直到它离开前台才停止。
 */
class PunishmentAccessibilityService : AccessibilityService() {

    companion object {
        private const val MAX_PRESSES = 10
        private const val PRESS_INTERVAL_MS = 250L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var blockingPkg: String? = null
    private var pressCount = 0

    private val backPresser = object : Runnable {
        override fun run() {
            val pkg = blockingPkg
            if (pkg == null || pressCount >= MAX_PRESSES) return
            performGlobalAction(GLOBAL_ACTION_BACK)
            pressCount++
            handler.postDelayed(this, PRESS_INTERVAL_MS)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        val blocking = blockingPkg
        if (blocking != null) {
            // 受限应用已离开前台，停止连续退出
            if (pkg != blocking) {
                stopBlocking()
            }
            return
        }

        if (!PunishmentManager.isRestrictionActive(this, pkg)) return
        startBlocking(pkg)
    }

    /** 开始连续按返回键（立即按第一次，之后每 250ms 一次，最多 10 次） */
    private fun startBlocking(pkg: String) {
        blockingPkg = pkg
        pressCount = 0
        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed(backPresser, PRESS_INTERVAL_MS)
        Toast.makeText(this, R.string.restriction_block_toast, Toast.LENGTH_SHORT).show()
    }

    private fun stopBlocking() {
        blockingPkg = null
        handler.removeCallbacks(backPresser)
    }

    override fun onInterrupt() {
        stopBlocking()
    }
}
