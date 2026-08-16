package com.example.myapp.data

/** UsageStats 事件流的无 Android 依赖计算器，便于测试跨事件边界的时长。 */
data class UsageTimelineEvent(
    val packageName: String,
    val timestampMs: Long,
    val foreground: Boolean
)

object UsageDurationCalculator {
    fun aggregate(
        events: List<UsageTimelineEvent>,
        startMs: Long,
        endMs: Long
    ): Map<String, Long> {
        if (endMs <= startMs) return emptyMap()
        val totals = mutableMapOf<String, Long>()
        val activeSince = mutableMapOf<String, Long>()

        events.asSequence()
            .filter { it.timestampMs in startMs..endMs }
            .sortedBy { it.timestampMs }
            .forEach { event ->
                val packageName = event.packageName
                if (event.foreground) {
                    if (packageName !in activeSince) {
                        activeSince[packageName] = event.timestampMs.coerceIn(startMs, endMs)
                    }
                } else {
                    val since = activeSince.remove(packageName) ?: return@forEach
                    totals[packageName] = (totals[packageName] ?: 0L) +
                        (event.timestampMs.coerceIn(startMs, endMs) - since).coerceAtLeast(0L)
                }
            }

        activeSince.forEach { (packageName, since) ->
            totals[packageName] = (totals[packageName] ?: 0L) + (endMs - since).coerceAtLeast(0L)
        }
        return totals.filterValues { it > 0L }
    }
}
