package com.example.myapp.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 娱乐额度与受限应用配置。 */
object PunishmentConfig {
    /** 手机使用统计中的娱乐应用包名。 */
    private val ENTERTAINMENT_PACKAGES = setOf(
        "com.bilibili.app.in",
        "tv.danmaku.bili",
        "com.xingin.xhs",
        "com.ss.android.ugc.aweme",
        "com.smile.gifmaker",
        "com.tencent.tmgp.sgame",
        "com.tencent.tmgp.pubgm",
        "com.miHoYo.Yuanshen"
    )

    /** UsageStatsManager 返回应用名称时使用的娱乐名单。 */
    private val PHONE_APP_NAMES = setOf(
        "抖音", "哔哩哔哩", "快手", "王者荣耀", "原神", "和平精英", "小红书"
    )

    fun isEntertainment(name: String, device: String): Boolean {
        val normalizedName = name.lowercase()
        if (
            normalizedName.contains("游戏") ||
            normalizedName.contains("娱乐") ||
            normalizedName.contains("哔哩哔哩") ||
            normalizedName.contains("bilibili")
        ) {
            return true
        }
        if (ENTERTAINMENT_PACKAGES.any { normalizedName == it.lowercase() }) return true
        return device == "phone" && name in PHONE_APP_NAMES
    }
}

/** 当前日期，格式为 yyyy-MM-dd。 */
object PunishmentDate {
    private val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    fun today(): String = format.format(Date())
}
