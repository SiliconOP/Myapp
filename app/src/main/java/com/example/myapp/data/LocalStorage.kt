package com.example.myapp.data

import android.content.Context
import android.util.Log
import java.io.File

/**
 * 本地存储模块：把文本内容（HTML、Markdown 等）以文件形式保存在应用私有目录。
 *
 * 为什么用文件而不是数据库：日报、md 都是整篇文本，按文件名存取最简单直观。
 * 以后要支持新的内容类型，只需要在这个类里加一个 saveXxx / loadXxx 方法。
 */
class LocalStorage(context: Context) {

    private val appContext = context.applicationContext
    private val rootDir = appContext.filesDir

    companion object {
        private const val TAG = "LocalStorage"
        private const val DAILY_BRIEF_DIR = "daily_brief"
        private const val MARKDOWN_DIR = "md"
    }

    /** 保存一段文本，自动创建需要的子目录；成功返回 true */
    fun saveText(relativePath: String, content: String): Boolean {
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
    fun loadText(relativePath: String): String? {
        return try {
            val file = File(rootDir, relativePath)
            if (file.exists()) file.readText() else null
        } catch (e: Exception) {
            Log.e(TAG, "读取失败: $relativePath", e)
            null
        }
    }

    /** 删除一段文本 */
    fun deleteText(relativePath: String): Boolean {
        return try {
            File(rootDir, relativePath).delete()
        } catch (e: Exception) {
            Log.e(TAG, "删除失败: $relativePath", e)
            false
        }
    }

    // ---- 每日简报：按日期存取 ----

    fun saveDailyBrief(date: String, html: String): Boolean =
        saveText("$DAILY_BRIEF_DIR/$date.html", html)

    fun loadDailyBrief(date: String): String? =
        loadText("$DAILY_BRIEF_DIR/$date.html")

    // ---- Markdown（后续扩展）----
    // 以后你可以把 md 文件存进 md/ 目录，或者打包到 assets/md/ 里，
    // 用下面的方法读取内容。

    fun saveMarkdown(name: String, content: String): Boolean =
        saveText("$MARKDOWN_DIR/$name.md", content)

    fun loadMarkdown(name: String): String? =
        loadText("$MARKDOWN_DIR/$name.md")

    /** 读取打包在应用 assets 里的文件，例如 assets/md/xxx.md */
    fun readAssetText(assetPath: String): String? {
        return try {
            appContext.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            Log.e(TAG, "读取 assets 文件失败: $assetPath", e)
            null
        }
    }
}
