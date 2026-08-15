package com.example.myapp.data

import android.content.Context
import android.util.Log
import java.io.File

/**
 * 日报缓存：把每天的 HTML 保存在应用私有目录。
 *
 * 为什么用文件而不是数据库：日报、md 都是整篇文本，按文件名存取最简单直观。
 */
class LocalStorage(context: Context) {

    private val appContext = context.applicationContext
    private val rootDir = appContext.filesDir

    companion object {
        private const val TAG = "LocalStorage"
        private const val DAILY_BRIEF_DIR = "daily_brief"
    }

    /** 保存一段文本，自动创建需要的子目录；成功返回 true */
    private fun saveText(relativePath: String, content: String): Boolean {
        return try {
            val file = File(rootDir, relativePath)
            file.parentFile?.mkdirs()
            file.writeText(content)
            Log.d(TAG, "已保存: $relativePath (${content.length} 字符)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "保存失败: $relativePath", e)
            false
        }
    }

    /** 读取一段文本；不存在或读取失败返回 null */
    private fun loadText(relativePath: String): String? {
        return try {
            val file = File(rootDir, relativePath)
            if (file.exists()) file.readText() else null
        } catch (e: Exception) {
            Log.e(TAG, "读取失败: $relativePath", e)
            null
        }
    }

    fun saveDailyBrief(date: String, html: String): Boolean =
        saveText("$DAILY_BRIEF_DIR/$date.html", html)

    fun loadDailyBrief(date: String): String? =
        loadText("$DAILY_BRIEF_DIR/$date.html")
}
