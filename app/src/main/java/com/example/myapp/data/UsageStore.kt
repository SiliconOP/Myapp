package com.example.myapp.data

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File

/**
 * 使用时长记录的本地存储：
 * 每条记录保存为 日期/设备.json（例如 usage_records/2026-08-05/tablet.json），
 * 支持按日期读取全部设备记录，用于每日汇总。
 */
class UsageStore(context: Context) {

    private val rootDir = File(context.applicationContext.filesDir, "usage_records")

    companion object {
        private const val TAG = "UsageStore"
    }

    /** 保存一条记录；同一天同一设备再次解析会覆盖 */
    fun saveRecord(record: UsageRecord): Boolean {
        return try {
            val dir = File(rootDir, record.date)
            dir.mkdirs()
            File(dir, "${record.device}.json").writeText(record.toJson().toString())
            Log.d(TAG, "已保存 ${record.date}/${record.device}")
            true
        } catch (e: Exception) {
            Log.e(TAG, "保存失败", e)
            false
        }
    }

    /** 某一天的全部设备记录 */
    fun loadRecords(date: String): List<UsageRecord> {
        val dir = File(rootDir, date)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.mapNotNull { f ->
                try {
                    UsageRecord.fromJson(JSONObject(f.readText()))
                } catch (e: Exception) {
                    Log.e(TAG, "读取记录失败: ${f.name}", e)
                    null
                }
            }
            ?.sortedBy { it.device }
            ?: emptyList()
    }

    /** 有记录的日期，按从新到旧排序 */
    fun availableDates(): List<String> {
        val dirs = rootDir.listFiles { f -> f.isDirectory } ?: return emptyList()
        return dirs.map { it.name }.sortedDescending()
    }
}
