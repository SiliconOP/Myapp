package com.example.myapp.data

/** 当前应用限制阶段。 */
enum class RestrictionPhase { RESTRICTED, WAITING, OPEN }

data class RestrictionSession(
    val waitUntilEpochMs: Long,
    val openUntilEpochMs: Long,
    val durationMinutes: Int
)

data class RestrictionStatus(
    val phase: RestrictionPhase,
    val remainingMs: Long
)

enum class RequestResult { STARTED, NOT_SELECTED, ALREADY_ACTIVE, INVALID_DURATION }

object RestrictionConfig {
    const val WAIT_DURATION_MS = 5 * 60 * 1000L
    val OPEN_DURATION_OPTIONS_MINUTES = listOf(5, 15, 30, 60)

    /** 必须始终处于受限列表的娱乐应用包名（覆盖哔哩哔哩常见包名变体）。 */
    val MANDATORY_PACKAGES = setOf(
        "tv.danmaku.bili",
        "com.bilibili.app.in",
        "com.xingin.xhs"
    )
}
