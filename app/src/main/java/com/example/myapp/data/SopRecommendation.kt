package com.example.myapp.data

import java.util.Calendar

/** 根据当前星期和时间决定 SOP 首页优先展示的区域。 */
object SopRecommendation {
    const val MORNING = "morning"
    const val WORKDAY = "workday"
    const val EVENING = "evening"
    const val WEEKEND = "weekend"

    fun current(calendar: Calendar = Calendar.getInstance()): String = recommend(
        dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK),
        hourOfDay = calendar.get(Calendar.HOUR_OF_DAY)
    )

    fun recommend(dayOfWeek: Int, hourOfDay: Int): String {
        require(dayOfWeek in Calendar.SUNDAY..Calendar.SATURDAY)
        require(hourOfDay in 0..23)

        if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) return WEEKEND
        if (hourOfDay < 5) return EVENING
        if (hourOfDay < 11) return MORNING
        if (dayOfWeek == Calendar.FRIDAY && hourOfDay >= 18) return WEEKEND
        if (hourOfDay >= 18) return EVENING
        return WORKDAY
    }
}
