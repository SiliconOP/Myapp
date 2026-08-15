package com.example.myapp.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 一次使用时长解析的结果记录（一台设备、一天一条）。
 */
data class UsageRecord(
    val date: String,
    val device: String,
    val deviceName: String,
    val totalMinutes: Int,
    val categoriesSum: Int,
    val categories: List<Pair<String, Int>>,
    val pageType: String,
    val notes: String,
    val entertainmentMinutes: Int,
    val dailyLimit: Int,
    val tolerance: Int,
    val overrun: Int,
    val generatedAt: String
) {

    fun toJson(): JSONObject = JSONObject().apply {
        put("date", date)
        put("device", device)
        put("device_name", deviceName)
        put("total_minutes", totalMinutes)
        put("categories_sum_minutes", categoriesSum)
        val arr = JSONArray()
        categories.forEach { (name, minutes) ->
            arr.put(JSONObject().put("name", name).put("minutes", minutes))
        }
        put("categories", arr)
        put("page_type", pageType)
        put("notes", notes)
        put("entertainment_minutes", entertainmentMinutes)
        put("daily_limit_minutes", dailyLimit)
        put("tolerance_minutes", tolerance)
        put("overrun_minutes", overrun)
        put("generated_at", generatedAt)
    }

    companion object {
        fun fromJson(obj: JSONObject): UsageRecord? {
            return try {
                val categories = mutableListOf<Pair<String, Int>>()
                val arr = obj.optJSONArray("categories") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    categories.add(item.optString("name") to item.optInt("minutes"))
                }
                UsageRecord(
                    date = obj.getString("date"),
                    device = obj.getString("device"),
                    deviceName = obj.optString("device_name", obj.getString("device")),
                    totalMinutes = obj.optInt("total_minutes"),
                    categoriesSum = obj.optInt("categories_sum_minutes"),
                    categories = categories,
                    pageType = obj.optString("page_type"),
                    notes = obj.optString("notes"),
                    entertainmentMinutes = obj.optInt("entertainment_minutes"),
                    dailyLimit = obj.optInt("daily_limit_minutes"),
                    tolerance = obj.optInt("tolerance_minutes"),
                    overrun = obj.optInt("overrun_minutes"),
                    generatedAt = obj.optString("generated_at")
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}
