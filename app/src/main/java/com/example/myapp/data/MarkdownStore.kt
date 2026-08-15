package com.example.myapp.data

import android.content.Context
import android.util.Log

/** 文件列表项：一个文件夹或一个 md 文件 */
data class MarkdownEntry(
    val name: String,
    val isDirectory: Boolean,
    val relativePath: String // 相对 assets/md 的路径
)

/**
 * Markdown 课程文件模块：浏览和读取打包在 assets/md 下的 md 文件。
 * 结构支持任意层级的子文件夹（例如 md/课程/第01章/正文.md）。
 */
class MarkdownStore(context: Context) {

    private val assets = context.applicationContext.assets

    companion object {
        private const val TAG = "MarkdownStore"
        private const val MD_ROOT = "md"
    }

    /** 列出某个目录下的子文件夹和 md 文件（文件夹在前，按名称排序） */
    fun listEntries(dir: String = ""): List<MarkdownEntry> {
        val dirPath = if (dir.isEmpty()) MD_ROOT else "$MD_ROOT/$dir"
        val names = assets.list(dirPath) ?: return emptyList()

        return names.mapNotNull { name ->
            val childPath = if (dir.isEmpty()) name else "$dir/$name"
            val fullPath = "$MD_ROOT/$childPath"
            // 判断是文件还是目录：能成功 open 的就是文件。
            // 注意不能用 assets.list() 判断——部分系统对文件调用 list() 也会返回空数组。
            val isFile = try {
                assets.open(fullPath).close()
                true
            } catch (e: Exception) {
                false
            }
            // 只显示文件夹和 .md 文件
            if (isFile && !name.endsWith(".md", ignoreCase = true)) return@mapNotNull null
            MarkdownEntry(name = name, isDirectory = !isFile, relativePath = childPath)
        }.sortedWith(compareBy({ !it.isDirectory }, { it.name }))
    }

    /** 读取某个 md 文件的文本内容 */
    fun readFile(relativePath: String): String? {
        return try {
            assets.open("$MD_ROOT/$relativePath")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        } catch (e: Exception) {
            Log.e(TAG, "读取 md 文件失败: $relativePath", e)
            null
        }
    }
}
