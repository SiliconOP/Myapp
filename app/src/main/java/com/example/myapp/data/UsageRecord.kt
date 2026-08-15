package com.example.myapp.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 一次使用时长解析的结果记录（一台设备、一天一条）。
 */
data class UsageRecord(
    val date: String,
    val device: String,
    val totalMinutes: Int,
    val categories: List<Pair<String, Int>>,
    val entertainmentMinutes: Int
) {

    fun toJson(): JSONObject = JSONObject().apply {
        put("date", date)
        put("device", device)
        put("total_minutes", totalMinutes)
        val arr = JSONArray()
        categories.forEach { (name, minutes) ->
            arr.put(JSONObject().put("name", name).put("minutes", minutes))
        }
        put("categories", arr)
        put("entertainment_minutes", entertainmentMinutes)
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
                    totalMinutes = obj.optInt("total_minutes"),
                    categories = categories,
                    entertainmentMinutes = obj.optInt("entertainment_minutes")
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}
