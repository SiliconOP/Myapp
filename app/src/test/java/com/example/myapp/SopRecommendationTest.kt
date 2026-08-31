package com.example.myapp

import com.example.myapp.data.SopRecommendation
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class SopRecommendationTest {
    @Test
    fun weekdayMorningShowsMorningRoutine() {
        assertEquals(SopRecommendation.MORNING, SopRecommendation.recommend(Calendar.MONDAY, 8))
        assertEquals(SopRecommendation.MORNING, SopRecommendation.recommend(Calendar.FRIDAY, 10))
    }

    @Test
    fun weekdayWorkHoursShowWorkdaySection() {
        assertEquals(SopRecommendation.WORKDAY, SopRecommendation.recommend(Calendar.TUESDAY, 11))
        assertEquals(SopRecommendation.WORKDAY, SopRecommendation.recommend(Calendar.FRIDAY, 17))
    }

    @Test
    fun eveningsAndLateNightShowClosingRoutine() {
        assertEquals(SopRecommendation.EVENING, SopRecommendation.recommend(Calendar.WEDNESDAY, 18))
        assertEquals(SopRecommendation.EVENING, SopRecommendation.recommend(Calendar.MONDAY, 2))
    }

    @Test
    fun weekendsAndFridayEveningShowWeekendSection() {
        assertEquals(SopRecommendation.WEEKEND, SopRecommendation.recommend(Calendar.FRIDAY, 18))
        assertEquals(SopRecommendation.WEEKEND, SopRecommendation.recommend(Calendar.SATURDAY, 9))
        assertEquals(SopRecommendation.WEEKEND, SopRecommendation.recommend(Calendar.SUNDAY, 20))
    }
}
