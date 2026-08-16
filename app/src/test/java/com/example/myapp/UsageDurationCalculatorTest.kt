package com.example.myapp

import com.example.myapp.data.UsageDurationCalculator
import com.example.myapp.data.UsageTimelineEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageDurationCalculatorTest {
    @Test
    fun pairsForegroundAndBackgroundEvents() {
        val result = UsageDurationCalculator.aggregate(
            listOf(
                UsageTimelineEvent("a", 100L, true),
                UsageTimelineEvent("a", 400L, false)
            ),
            0L,
            1_000L
        )
        assertEquals(300L, result["a"])
    }

    @Test
    fun closesOngoingSessionAtQueryEnd() {
        val result = UsageDurationCalculator.aggregate(
            listOf(UsageTimelineEvent("a", 500L, true)),
            0L,
            1_000L
        )
        assertEquals(500L, result["a"])
    }

    @Test
    fun duplicateForegroundEventsDoNotDoubleCount() {
        val result = UsageDurationCalculator.aggregate(
            listOf(
                UsageTimelineEvent("a", 100L, true),
                UsageTimelineEvent("a", 110L, true),
                UsageTimelineEvent("a", 400L, false)
            ),
            0L,
            1_000L
        )
        assertEquals(300L, result["a"])
    }
}
