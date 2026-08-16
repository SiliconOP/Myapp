package com.example.myapp

import com.example.myapp.data.RestrictionPhase
import com.example.myapp.data.RestrictionSchedule
import com.example.myapp.data.RestrictionSession
import com.example.myapp.data.RestrictionStateMachine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class RestrictionScheduleTest {
    private fun time(hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun unlockWindowCoversEveningAndMorningOnly() {
        assertEquals(true, RestrictionSchedule.isDailyUnlockWindow(time(20, 30)))
        assertEquals(true, RestrictionSchedule.isDailyUnlockWindow(time(8, 29)))
        assertEquals(false, RestrictionSchedule.isDailyUnlockWindow(time(8, 30)))
        assertEquals(false, RestrictionSchedule.isDailyUnlockWindow(time(12, 0)))
    }

    @Test
    fun selectedAppIsGloballyUnlockedDuringWindow() {
        val session = RestrictionSession(0L, Long.MAX_VALUE, 60)
        assertEquals(
            RestrictionPhase.UNLOCKED,
            RestrictionStateMachine.status(true, session, time(21, 0))?.phase
        )
    }
}
