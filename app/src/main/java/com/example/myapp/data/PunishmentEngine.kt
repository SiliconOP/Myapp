package com.example.myapp.data

/**
 * 娱乐限额结算引擎：纯逻辑、无 IO。
 * 规则：当天限额 3 小时（180 分钟），用尽即进入娱乐限制；
 * 无结转、无第二天惩罚、缺失数据不惩罚。
 */
object PunishmentEngine {

    /**
     * 结算某一天（同一天只结算一次）：
     * - actualMinutes 为 null 表示当天没有娱乐数据（仅记录，不惩罚）；
     * - 实际娱乐达到 180 分钟即视为额度用尽（status=overrun），
     *   当天是否限制由 PunishmentManager.isRestrictionActive 动态判断。
     */
    fun settle(date: String, actualMinutes: Int?, state: PunishmentState) {
        if (state.settlements.containsKey(date)) return

        val allowance = PunishmentConfig.BASE_ALLOWANCE_MINUTES
        val overrun = if (actualMinutes != null) maxOf(0, actualMinutes - allowance) else 0
        val status = when {
            actualMinutes == null -> "missing"
            overrun > 0 -> "overrun"
            else -> "normal"
        }

        state.settlements[date] = DailySettlement(
            date = date,
            actualMinutes = actualMinutes,
            allowanceMinutes = allowance,
            overrunMinutes = overrun,
            status = status
        )
    }
}
