package com.example.myapp.data

/** 无 IO 的限制状态计算，所有时间均使用持久化的绝对时间戳。 */
object RestrictionStateMachine {
    fun status(
        selected: Boolean,
        session: RestrictionSession?,
        nowEpochMs: Long
    ): RestrictionStatus? {
        if (!selected) return null
        if (RestrictionSchedule.isDailyUnlockWindow(nowEpochMs)) {
            return RestrictionStatus(
                RestrictionPhase.UNLOCKED,
                RestrictionSchedule.millisUntilDailyUnlockEnds(nowEpochMs)
            )
        }
        if (session == null || nowEpochMs >= session.openUntilEpochMs) {
            return RestrictionStatus(RestrictionPhase.RESTRICTED, 0L)
        }
        if (nowEpochMs < session.waitUntilEpochMs) {
            return RestrictionStatus(RestrictionPhase.WAITING, session.waitUntilEpochMs - nowEpochMs)
        }
        return RestrictionStatus(RestrictionPhase.OPEN, session.openUntilEpochMs - nowEpochMs)
    }
}
