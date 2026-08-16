package com.example.myapp.data

/** 当前应用限制阶段。 */
enum class RestrictionPhase { RESTRICTED, WAITING, OPEN, UNLOCKED }

data class RestrictionSession(
    val waitUntilEpochMs: Long,
    val openUntilEpochMs: Long,
    val durationMinutes: Int
)

data class RestrictionStatus(
    val phase: RestrictionPhase,
    val remainingMs: Long
)

enum class RequestResult { STARTED, NOT_SELECTED, ALREADY_ACTIVE, INVALID_DURATION, GLOBALLY_UNLOCKED }

object RestrictionConfig {
    const val WAIT_DURATION_MS = 5 * 60 * 1000L
    const val DAILY_UNLOCK_START_HOUR = 20
    const val DAILY_UNLOCK_START_MINUTE = 30
    const val DAILY_UNLOCK_END_HOUR = 8
    const val DAILY_UNLOCK_END_MINUTE = 30
    val OPEN_DURATION_OPTIONS_MINUTES = listOf(5, 15, 30, 60)

    /** 必须始终处于受限列表的娱乐应用包名（覆盖哔哩哔哩常见包名变体）。 */
    val MANDATORY_PACKAGES = setOf(
        "tv.danmaku.bili",
        "com.bilibili.app.in",
        "com.xingin.xhs"
    )
}
