package com.example.myapp

import com.example.myapp.data.RestrictionPhase
import com.example.myapp.data.RestrictionConfig
import com.example.myapp.data.RestrictionSession
import com.example.myapp.data.RestrictionStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestrictionStateMachineTest {
    private val session = RestrictionSession(
        waitUntilEpochMs = 1_300L,
        openUntilEpochMs = 1_900L,
        durationMinutes = 10
    )

    @Test
    fun noSessionIsRestricted() {
        assertEquals(RestrictionPhase.RESTRICTED, RestrictionStateMachine.status(true, null, 1_000L)?.phase)
    }

    @Test
    fun waitingEndsExactlyAtBoundary() {
        assertEquals(RestrictionPhase.WAITING, RestrictionStateMachine.status(true, session, 1_299L)?.phase)
        assertEquals(600L, RestrictionStateMachine.status(true, session, 1_300L)?.remainingMs)
        assertEquals(RestrictionPhase.OPEN, RestrictionStateMachine.status(true, session, 1_300L)?.phase)
    }

    @Test
    fun openEndsExactlyAtBoundary() {
        assertEquals(RestrictionPhase.OPEN, RestrictionStateMachine.status(true, session, 1_899L)?.phase)
        assertEquals(RestrictionPhase.RESTRICTED, RestrictionStateMachine.status(true, session, 1_900L)?.phase)
    }

    @Test
    fun unselectedAppsHaveNoRestrictionState() {
        assertNull(RestrictionStateMachine.status(false, session, 1_000L))
    }

    @Test
    fun independentSessionsDoNotAffectEachOther() {
        val other = RestrictionSession(2_000L, 2_600L, 10)
        assertEquals(RestrictionPhase.WAITING, RestrictionStateMachine.status(true, session, 1_100L)?.phase)
        assertEquals(RestrictionPhase.WAITING, RestrictionStateMachine.status(true, other, 1_100L)?.phase)
    }

    @Test
    fun mandatoryEntertainmentPackagesAreConfigured() {
        assertEquals(
            setOf("tv.danmaku.bili", "com.bilibili.app.in", "com.xingin.xhs"),
            RestrictionConfig.MANDATORY_PACKAGES
        )
    }
}
