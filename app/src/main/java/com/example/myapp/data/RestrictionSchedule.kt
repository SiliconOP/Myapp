package com.example.myapp.data

import java.util.Calendar

/** 手机端每天固定的全局解禁时段：20:30 至次日 08:30。 */
object RestrictionSchedule {
    fun isDailyUnlockWindow(nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        val now = Calendar.getInstance().apply { timeInMillis = nowEpochMs }
        val minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val start = RestrictionConfig.DAILY_UNLOCK_START_HOUR * 60 +
            RestrictionConfig.DAILY_UNLOCK_START_MINUTE
        val end = RestrictionConfig.DAILY_UNLOCK_END_HOUR * 60 +
            RestrictionConfig.DAILY_UNLOCK_END_MINUTE
        return minutes >= start || minutes < end
    }

    fun millisUntilDailyUnlockEnds(nowEpochMs: Long = System.currentTimeMillis()): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowEpochMs }
        val end = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, RestrictionConfig.DAILY_UNLOCK_END_HOUR)
            set(Calendar.MINUTE, RestrictionConfig.DAILY_UNLOCK_END_MINUTE)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return (end.timeInMillis - nowEpochMs).coerceAtLeast(0L)
    }
}
