package com.example.myapp.data

import android.content.Context
import java.io.File

data class SopLocalDocument(
    val displayName: String,
    val markdown: String
)

/** 将当前 SOP 保存到 App 私有目录，卸载或清除数据前一直可用。 */
class SopLocalStore(private val appFilesDir: File) {

    constructor(context: Context) : this(context.applicationContext.filesDir)

    companion object {
        const val RELATIVE_DOCUMENT_PATH = "sop/current.md"
        private const val RELATIVE_NAME_PATH = "sop/display_name.txt"
        private const val DEFAULT_DISPLAY_NAME = "生活SOP.md"
        const val MAX_DOCUMENT_CHARS = 2_000_000
    }

    private val documentFile = File(appFilesDir, RELATIVE_DOCUMENT_PATH)
    private val nameFile = File(appFilesDir, RELATIVE_NAME_PATH)

    fun hasDocument(): Boolean = documentFile.isFile

    fun read(): SopLocalDocument? {
        if (!documentFile.isFile) return null
        val markdown = documentFile.readText(Charsets.UTF_8)
        require(markdown.length <= MAX_DOCUMENT_CHARS) { "SOP file is too large" }
        val displayName = nameFile.takeIf(File::isFile)
            ?.readText(Charsets.UTF_8)
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: DEFAULT_DISPLAY_NAME
        return SopLocalDocument(displayName, markdown)
    }

    fun save(markdown: String, displayName: String) {
        require(markdown.length <= MAX_DOCUMENT_CHARS) { "SOP file is too large" }
        val directory = documentFile.parentFile ?: error("SOP directory is unavailable")
        check(directory.isDirectory || directory.mkdirs()) { "Unable to create SOP directory" }
        documentFile.writeText(markdown, Charsets.UTF_8)
        nameFile.writeText(safeDisplayName(displayName), Charsets.UTF_8)
    }

    private fun safeDisplayName(value: String): String = value
        .replace('\r', ' ')
        .replace('\n', ' ')
        .trim()
        .take(120)
        .ifEmpty { DEFAULT_DISPLAY_NAME }
}
