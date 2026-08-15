package com.example.myapp.data

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 娱乐额度惩罚的核心配置（OathOS 交接文档第 11 节建议值）
 */
object PunishmentConfig {
    const val BASE_ALLOWANCE_MINUTES = 180
    /** 每天 20:30 之后解除所有娱乐限制 */
    const val RESTRICTION_END_HOUR = 20
    const val RESTRICTION_END_MINUTE = 30

    /** 触底限制的应用包名（哔哩哔哩 / 小红书） */
    val RESTRICTED_PACKAGES = listOf(
        "com.bilibili.app.in",
        "tv.danmaku.bili",
        "com.xingin.xhs"
    )

    /** 娱乐应用包名名单（手机自动读取用） */
    val ENTERTAINMENT_PACKAGES = listOf(
        "com.bilibili.app.in",
        "tv.danmaku.bili",
        "com.xingin.xhs",
        "com.ss.android.ugc.aweme",
        "com.smile.gifmaker",
        "com.tencent.tmgp.sgame",
        "com.tencent.tmgp.pubgm",
        "com.miHoYo.Yuanshen"
    )

    /** 与 settings.json 相同的娱乐名称清单 */
    val IPAD_CATEGORIES = listOf("娱乐", "游戏", "社交")
    val REDMI_APPS = listOf("抖音", "哔哩哔哩", "快手", "王者荣耀", "原神", "和平精英", "小红书")

    /** 娱乐判定：名称含关键词、命中包名名单、或命中设备名称清单 */
    fun isEntertainment(name: String, device: String): Boolean {
        val n = name.lowercase()
        if (n.contains("游戏") || n.contains("娱乐") || n.contains("哔哩哔哩") || n.contains("bilibili")) {
            return true
        }
        if (ENTERTAINMENT_PACKAGES.any { n == it.lowercase() }) return true
        return when (device) {
            "phone" -> name in REDMI_APPS
            "tablet" -> name in IPAD_CATEGORIES
            else -> false
        }
    }

}

/** 触底限制记录：某天对受限应用启用自动退出 */
data class PunishmentRestriction(
    val date: String,
    val packages: List<String>,
    val reason: String // floor_hit
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("date", date)
        put("packages", org.json.JSONArray(packages))
        put("reason", reason)
    }

    companion object {
        fun fromJson(o: JSONObject) = PunishmentRestriction(
            date = o.getString("date"),
            packages = o.getJSONArray("packages").let { arr ->
                (0 until arr.length()).map { arr.getString(it) }
            },
            reason = o.getString("reason")
        )
    }
}

/** 一次惩罚扣减：某天触发，未来连续 3 天每天生效 */
data class PunishmentReduction(
    val sourceDate: String,
    val effectDate: String,
    val reason: String, // overrun / missing
    val minutes: Int
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("source_date", sourceDate)
        put("effect_date", effectDate)
        put("reason", reason)
        put("minutes", minutes)
    }

    companion object {
        fun fromJson(o: JSONObject) = PunishmentReduction(
            sourceDate = o.getString("source_date"),
            effectDate = o.getString("effect_date"),
            reason = o.getString("reason"),
            minutes = o.getInt("minutes")
        )
    }
}

/** 结转记录：fromDate 未用满的额度按 1/3 转入 toDate */
data class CarryoverRecord(
    val fromDate: String,
    val toDate: String,
    val minutes: Int
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("from_date", fromDate)
        put("to_date", toDate)
        put("minutes", minutes)
    }

    companion object {
        fun fromJson(o: JSONObject) = CarryoverRecord(
            fromDate = o.getString("from_date"),
            toDate = o.getString("to_date"),
            minutes = o.getInt("minutes")
        )
    }
}

/** 某一天的结算结果 */
data class DailySettlement(
    val date: String,
    val actualMinutes: Int?, // null = 未见结果
    val allowanceMinutes: Int,
    val overrunMinutes: Int,
    val status: String // normal / overrun / missing
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("date", date)
        put("actual_minutes", actualMinutes ?: JSONObject.NULL)
        put("allowance_minutes", allowanceMinutes)
        put("overrun_minutes", overrunMinutes)
        put("status", status)
    }

    companion object {
        fun fromJson(o: JSONObject) = DailySettlement(
            date = o.getString("date"),
            actualMinutes = if (o.isNull("actual_minutes")) null else o.getInt("actual_minutes"),
            allowanceMinutes = o.getInt("allowance_minutes"),
            overrunMinutes = o.getInt("overrun_minutes"),
            status = o.getString("status")
        )
    }
}

/** 惩罚流程的全部持久化状态 */
class PunishmentState {
    val settlements: MutableMap<String, DailySettlement> = mutableMapOf()
    val reductions: MutableList<PunishmentReduction> = mutableListOf()
    val carryovers: MutableList<CarryoverRecord> = mutableListOf()
    val restrictions: MutableList<PunishmentRestriction> = mutableListOf()

    /** 某天的允许额度：固定 3 小时 */
    fun allowanceFor(date: String): Int = PunishmentConfig.BASE_ALLOWANCE_MINUTES
}

/** 日期工具：yyyy-MM-dd 字符串的加减 */
object PunishmentDate {
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    fun today(): String = fmt.format(Date())

    fun addDays(date: String, days: Int): String {
        val c = Calendar.getInstance()
        val parsed = fmt.parse(date) ?: return date
        c.time = parsed
        c.add(Calendar.DAY_OF_YEAR, days)
        return fmt.format(c.time)
    }
}
