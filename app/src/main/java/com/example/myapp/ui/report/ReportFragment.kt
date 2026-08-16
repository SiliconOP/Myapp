package com.example.myapp.ui.report

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import com.example.myapp.R
import com.example.myapp.data.LocalStorage
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 日报页：
 * 1. 打开时优先读取本地缓存（当天简报），没网也能看；
 * 2. 没有缓存时联网下载，成功后自动存入本地；
 * 3. 右上角的刷新按钮可以强制重新下载，更新成最新内容。
 */
class ReportFragment : Fragment() {

    companion object {
        private const val TAG = "ReportFragment"
        private const val BRIEF_URL = "https://siliconop.github.io/MyDailyBrief/"
        // 显示本地 HTML 时的基准地址：必须带结尾斜杠，
        // 否则 archive.html 这类相对链接会被解析成 https://siliconop.github.io/archive.html（404）
        private const val BRIEF_BASE_URL = "https://siliconop.github.io/MyDailyBrief/"
    }

    private var localStorage: LocalStorage? = null
    private var webView: WebView? = null
    private var progressBar: ProgressBar? = null
    private var errorLayout: LinearLayout? = null
    private var isFetching = false
    private var backCallback: OnBackPressedCallback? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_report, container, false)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        localStorage = LocalStorage(requireContext())
        webView = view.findViewById(R.id.web_view)
        progressBar = view.findViewById(R.id.progress_bar)
        errorLayout = view.findViewById(R.id.error_layout)

        view.findViewById<Button>(R.id.btn_retry).setOnClickListener { loadBrief() }
        view.findViewById<ImageButton>(R.id.btn_refresh).setOnClickListener { refreshFromNetwork() }

        webView?.apply {
            settings.javaScriptEnabled = true // 部分网页需要 JS 才能正常显示
            settings.domStorageEnabled = true
            settings.useWideViewPort = true // 没有适配手机的网页也能横向铺满
            settings.loadWithOverviewMode = true

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    injectViewportIfMissing(view)
                    Log.d(TAG, "页面加载完成: $url")
                    // 页面导航后更新返回键的可用状态
                    updateBackEnabled()
                }
            }
        }

        // 返回键：日报页里如果 WebView 有浏览历史（比如点进了链接），先回上一页，而不是退出应用
        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                val wv = webView
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                }
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backCallback!!)
        updateBackEnabled()

        loadBrief()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        updateBackEnabled()
    }

    /**
     * 只在日报页可见、且 WebView 有历史可回退时，才拦截返回键。
     * 如果拦截了却没有可回退的历史，按返回会无效，导致 App 退不出去。
     */
    private fun updateBackEnabled() {
        backCallback?.isEnabled = !isHidden && webView?.canGoBack() == true
    }

    /** 优先用本地缓存；当天没有缓存才联网下载 */
    private fun loadBrief() {
        val cached = localStorage?.loadDailyBrief(todayKey())
        if (cached != null) {
            Log.d(TAG, "命中本地缓存，直接显示")
            showHtml(cached)
        } else {
            fetchAndSave(showErrorOnFail = true)
        }
    }

    /** 手动刷新：强制联网重新下载，成功后覆盖本地缓存 */
    private fun refreshFromNetwork() {
        fetchAndSave(showErrorOnFail = false) { success ->
            if (!success) {
                Toast.makeText(requireContext(), R.string.report_refresh_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * 联网下载当天简报并存入本地，然后显示。
     * 下载放在后台线程，避免卡住界面。
     */
    private fun fetchAndSave(showErrorOnFail: Boolean, onDone: ((Boolean) -> Unit)? = null) {
        if (isFetching) return
        isFetching = true
        progressBar?.visibility = View.VISIBLE
        errorLayout?.visibility = View.GONE

        Thread {
            val html = fetchHtml()
            val saved = if (html != null) {
                localStorage?.saveDailyBrief(todayKey(), html) == true
            } else {
                false
            }
            if (saved) Log.d(TAG, "简报已存入本地缓存")

            view?.post {
                isFetching = false
                progressBar?.visibility = View.GONE
                if (html != null) {
                    errorLayout?.visibility = View.GONE
                    showHtml(html)
                } else if (showErrorOnFail) {
                    errorLayout?.visibility = View.VISIBLE
                }
                onDone?.invoke(html != null)
            }
        }.start()
    }

    /** 用 HttpURLConnection 下载网页原始 HTML */
    private fun fetchHtml(): String? {
        return try {
            val connection = URL(BRIEF_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = true
            try {
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            Log.e(TAG, "联网获取简报失败", e)
            null
        }
    }

    /** 把 HTML 显示到 WebView；baseUrl 用网页地址，页面里的相对链接仍可点击 */
    private fun showHtml(html: String) {
        webView?.loadDataWithBaseURL(BRIEF_BASE_URL, html, "text/html", "UTF-8", BRIEF_BASE_URL)
    }

    /** 今天的日期作为缓存 key，例如 2026-08-01 */
    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    /** 网页如果没有写 viewport，就补一个，保证手机上按正常字号显示 */
    private fun injectViewportIfMissing(view: WebView?) {
        view?.evaluateJavascript(
            """
            if (!document.querySelector('meta[name="viewport"]')) {
                var meta = document.createElement('meta');
                meta.name = 'viewport';
                meta.content = 'width=device-width, initial-scale=1.0';
                document.head.appendChild(meta);
            }
            """.trimIndent(),
            null
        )
    }

    override fun onDestroyView() {
        // 从父容器移除并销毁 WebView，避免内存泄漏
        webView?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        webView = null
        super.onDestroyView()
    }
}
