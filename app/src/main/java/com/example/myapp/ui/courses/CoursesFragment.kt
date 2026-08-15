package com.example.myapp.ui.courses

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.myapp.R
import com.example.myapp.data.MarkdownEntry
import com.example.myapp.data.MarkdownStore
import org.json.JSONObject

/**
 * 课程页：浏览 assets/md 下的文件夹，点进文件夹逐层查看，选中 md 文件后阅读。
 */
class CoursesFragment : Fragment() {

    companion object {
        private const val TAG = "CoursesFragment"
    }

    private var markdownStore: MarkdownStore? = null
    private var adapter: FileAdapter? = null
    private var currentDir = "" // 相对 assets/md 的路径，"" 表示根目录
    private var backCallback: OnBackPressedCallback? = null
    private var templateHtml: String? = null
    private var pendingMdJson: String? = null

    private var listView: View? = null
    private var readerView: View? = null
    private var webView: WebView? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_courses, container, false)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        markdownStore = MarkdownStore(requireContext())
        listView = view.findViewById(R.id.list_view)
        readerView = view.findViewById(R.id.reader_view)

        val rvFiles = view.findViewById<RecyclerView>(R.id.rv_files)
        rvFiles.layoutManager = LinearLayoutManager(requireContext())
        adapter = FileAdapter { entry -> onEntryClick(entry) }
        rvFiles.adapter = adapter

        view.findViewById<ImageButton>(R.id.btn_back).setOnClickListener { goUp() }
        view.findViewById<ImageButton>(R.id.btn_reader_back).setOnClickListener { closeReader() }

        webView = view.findViewById<WebView>(R.id.reader_webview).apply {
            settings.javaScriptEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    // 模板加载完成后，把 md 文本注入渲染
                    pendingMdJson?.let { view?.evaluateJavascript("renderMarkdown($it)", null) }
                }
            }
        }

        // 返回键：先关阅读器，再逐级返回上级文件夹；根目录不拦截（交给系统退出）
        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (readerView?.visibility == View.VISIBLE) {
                    closeReader()
                } else if (currentDir.isNotEmpty()) {
                    navigateTo(parentDir(currentDir))
                }
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backCallback!!)

        loadDir("")
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        updateBackEnabled()
    }

    private fun onEntryClick(entry: MarkdownEntry) {
        if (entry.isDirectory) {
            navigateTo(entry.relativePath)
        } else {
            openReader(entry)
        }
    }

    /** 进入某个目录，刷新文件列表 */
    private fun loadDir(dir: String) {
        currentDir = dir
        val pathText = if (dir.isEmpty()) {
            getString(R.string.tab_courses)
        } else {
            getString(R.string.tab_courses) + " / " + dir.replace("/", " / ")
        }
        view?.findViewById<TextView>(R.id.tv_path)?.text = pathText

        val entries = markdownStore?.listEntries(dir).orEmpty()
        adapter?.submit(entries)
        view?.findViewById<TextView>(R.id.tv_empty)?.visibility =
            if (entries.isEmpty()) View.VISIBLE else View.GONE
        updateBackEnabled()
    }

    private fun navigateTo(dir: String) = loadDir(dir)

    private fun goUp() {
        if (currentDir.isNotEmpty()) loadDir(parentDir(currentDir))
    }

    private fun parentDir(dir: String): String = dir.substringBeforeLast('/', "")

    /** 打开阅读器，读取并渲染 md 文件 */
    private fun openReader(entry: MarkdownEntry) {
        readerView?.visibility = View.VISIBLE
        listView?.visibility = View.GONE
        view?.findViewById<TextView>(R.id.tv_reader_title)?.text = entry.name
        updateBackEnabled()

        Thread {
            val content = markdownStore?.readFile(entry.relativePath)
            val baseUrl = buildMdBaseUrl(entry.relativePath.substringBeforeLast('/', ""))
            view?.post {
                if (content != null) {
                    renderMarkdown(content, baseUrl)
                } else {
                    renderMarkdown("# 读取失败\n请稍后重试", baseUrl)
                }
            }
        }.start()
    }

    private fun closeReader() {
        readerView?.visibility = View.GONE
        listView?.visibility = View.VISIBLE
        updateBackEnabled()
    }

    /**
     * 生成 md 文件所在目录的 file:// 地址（带结尾斜杠）。
     * 用它作为 WebView 基准地址，md 里的相对图片路径（如 images/xx.jpg）才能正确加载。
     */
    private fun buildMdBaseUrl(relativeDir: String): String {
        val encoded = Uri.encode(relativeDir, "/")
        return "file:///android_asset/md/$encoded/"
    }

    /** 把 md 文本交给阅读器模板渲染 */
    private fun renderMarkdown(md: String, baseUrl: String) {
        val template = readTemplate() ?: return
        pendingMdJson = JSONObject.quote(md)
        webView?.loadDataWithBaseURL(baseUrl, template, "text/html", "UTF-8", null)
    }

    /** 读取阅读器 HTML 模板（带 marked / MathJax / highlight 的页面） */
    private fun readTemplate(): String? {
        if (templateHtml == null) {
            templateHtml = try {
                requireContext().assets.open("reader/reader_template.html")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            } catch (e: Exception) {
                Log.e(TAG, "读取阅读器模板失败", e)
                null
            }
        }
        return templateHtml
    }

    /** 更新返回键是否拦截：阅读器打开、或不在根目录时拦截 */
    private fun updateBackEnabled() {
        backCallback?.isEnabled =
            !isHidden && (readerView?.visibility == View.VISIBLE || currentDir.isNotEmpty())
    }

    override fun onDestroyView() {
        // 从父容器移除并销毁 WebView，避免内存泄漏
        webView?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        webView = null
        templateHtml = null
        pendingMdJson = null
        super.onDestroyView()
    }
}

/** 文件列表适配器：显示文件夹（带文件夹图标）和 md 文件（带文档图标） */
private class FileAdapter(
    private val onClick: (MarkdownEntry) -> Unit
) : RecyclerView.Adapter<FileAdapter.FileHolder>() {

    private val items = mutableListOf<MarkdownEntry>()

    fun submit(newItems: List<MarkdownEntry>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    class FileHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.item_icon)
        val name: TextView = view.findViewById(R.id.item_name)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FileHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_markdown, parent, false)
        return FileHolder(view)
    }

    override fun onBindViewHolder(holder: FileHolder, position: Int) {
        val entry = items[position]
        holder.icon.setImageResource(
            if (entry.isDirectory) R.drawable.ic_folder else R.drawable.ic_menu_book
        )
        holder.name.text = entry.name
        holder.itemView.setOnClickListener { onClick(entry) }
    }

    override fun getItemCount(): Int = items.size
}
