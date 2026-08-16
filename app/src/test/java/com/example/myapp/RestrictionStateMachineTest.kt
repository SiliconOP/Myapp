package com.example.myapp

import com.example.myapp.data.RestrictionPhase
import com.example.myapp.data.RestrictionConfig
import com.example.myapp.data.RestrictionSession
import com.example.myapp.data.RestrictionStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class RestrictionStateMachineTest {
    private val base = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    private val session = RestrictionSession(
        waitUntilEpochMs = base + 300L,
        openUntilEpochMs = base + 900L,
        durationMinutes = 10
    )

    @Test
    fun noSessionIsRestricted() {
        assertEquals(RestrictionPhase.RESTRICTED, RestrictionStateMachine.status(true, null, base)?.phase)
    }

    @Test
    fun waitingEndsExactlyAtBoundary() {
        assertEquals(RestrictionPhase.WAITING, RestrictionStateMachine.status(true, session, base + 299L)?.phase)
        assertEquals(600L, RestrictionStateMachine.status(true, session, base + 300L)?.remainingMs)
        assertEquals(RestrictionPhase.OPEN, RestrictionStateMachine.status(true, session, base + 300L)?.phase)
    }

    @Test
    fun openEndsExactlyAtBoundary() {
        assertEquals(RestrictionPhase.OPEN, RestrictionStateMachine.status(true, session, base + 899L)?.phase)
        assertEquals(RestrictionPhase.RESTRICTED, RestrictionStateMachine.status(true, session, base + 900L)?.phase)
    }

    @Test
    fun unselectedAppsHaveNoRestrictionState() {
        assertNull(RestrictionStateMachine.status(false, session, base))
    }

    @Test
    fun independentSessionsDoNotAffectEachOther() {
        val other = RestrictionSession(base + 1_000L, base + 1_600L, 10)
        assertEquals(RestrictionPhase.WAITING, RestrictionStateMachine.status(true, session, base + 100L)?.phase)
        assertEquals(RestrictionPhase.WAITING, RestrictionStateMachine.status(true, other, base + 100L)?.phase)
    }

    @Test
    fun mandatoryEntertainmentPackagesAreConfigured() {
        assertEquals(
            setOf("tv.danmaku.bili", "com.bilibili.app.in", "com.xingin.xhs"),
            RestrictionConfig.MANDATORY_PACKAGES
        )
    }
}
