package com.example.myapp.ui.sop

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.example.myapp.R
import com.example.myapp.data.SopLocalDocument
import com.example.myapp.data.SopLocalStore
import com.example.myapp.data.SopRecommendation
import com.google.android.material.button.MaterialButton
import org.json.JSONObject
import java.io.ByteArrayInputStream

/**
 * 独立 SOP 阅读页。正文保存到 App 私有目录，
 * 不进入课程 Markdown 目录，也不会上传到网络。
 */
class SopFragment : Fragment() {

    companion object {
        private const val TEMPLATE_URL = "file:///android_asset/sop/sop_template.html"
    }

    private lateinit var localStore: SopLocalStore
    private var webView: WebView? = null
    private var progressBar: ProgressBar? = null
    private var emptyLayout: LinearLayout? = null
    private var emptyTitle: TextView? = null
    private var emptyHint: TextView? = null
    private var filenameView: TextView? = null
    private var reloadButton: ImageButton? = null
    private var templateReady = false
    private var pendingMarkdownJson: String? = null
    private var pendingRecommendationJson: String? = null
    private var loadVersion = 0

    private val documentPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        importDocument(uri)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_sop, container, false)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        localStore = SopLocalStore(requireContext())
        webView = view.findViewById(R.id.sop_webview)
        progressBar = view.findViewById(R.id.sop_progress)
        emptyLayout = view.findViewById(R.id.sop_empty_layout)
        emptyTitle = view.findViewById(R.id.tv_sop_empty_title)
        emptyHint = view.findViewById(R.id.tv_sop_empty_hint)
        filenameView = view.findViewById(R.id.tv_sop_filename)
        reloadButton = view.findViewById(R.id.btn_sop_reload)

        val chooseFile = View.OnClickListener { openDocumentPicker() }
        view.findViewById<ImageButton>(R.id.btn_sop_choose).setOnClickListener(chooseFile)
        view.findViewById<MaterialButton>(R.id.btn_sop_empty_choose).setOnClickListener(chooseFile)
        reloadButton?.setOnClickListener { loadLocalDocument() }

        webView?.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    if (url == TEMPLATE_URL) {
                        templateReady = true
                        renderPendingDocument()
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val uri = request?.url ?: return true
                    if (uri.scheme == "http" || uri.scheme == "https") {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }
                    return true
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val scheme = request?.url?.scheme
                    if (scheme == "http" || scheme == "https") {
                        return WebResourceResponse(
                            "text/plain",
                            "UTF-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return super.shouldInterceptRequest(view, request)
                }
            }
        }

        if (localStore.hasDocument()) loadLocalDocument() else showEmptyState()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && view != null && ::localStore.isInitialized && localStore.hasDocument()) {
            loadLocalDocument()
        }
    }

    private fun openDocumentPicker() {
        documentPicker.launch(arrayOf("text/markdown", "text/plain", "text/*", "application/octet-stream"))
    }

    /** 导入时复制到 App 私有目录，之后不再依赖原文件或系统授权。 */
    private fun importDocument(uri: Uri) {
        val version = ++loadVersion
        showLoadingState()
        val appContext = requireContext().applicationContext
        val importedName = displayName(uri)
        Thread {
            val result = runCatching {
                val markdown = appContext.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: error("Unable to open SOP document")
                localStore.save(markdown, importedName)
                localStore.read() ?: error("Unable to save SOP document")
            }
            view?.post {
                if (!isAdded || version != loadVersion) return@post
                result.onSuccess(::showDocument).onFailure { showReadError() }
            }
        }.start()
    }

    private fun loadLocalDocument() {
        val version = ++loadVersion
        showLoadingState()
        Thread {
            val result = runCatching {
                localStore.read() ?: error("No local SOP document")
            }
            view?.post {
                if (!isAdded || version != loadVersion) return@post
                result.onSuccess(::showDocument).onFailure { showReadError() }
            }
        }.start()
    }

    private fun showDocument(document: SopLocalDocument) {
        filenameView?.text = getString(R.string.sop_file_loaded, document.displayName)
        reloadButton?.visibility = View.VISIBLE
        queueDocument(document.markdown)
    }

    private fun queueDocument(markdown: String) {
        pendingMarkdownJson = JSONObject.quote(markdown)
        pendingRecommendationJson = JSONObject.quote(SopRecommendation.current())
        if (templateReady) {
            renderPendingDocument()
        } else {
            webView?.loadUrl(TEMPLATE_URL)
        }
    }

    private fun renderPendingDocument() {
        val markdown = pendingMarkdownJson ?: return
        val recommendation = pendingRecommendationJson ?: return
        webView?.evaluateJavascript("window.renderSop($markdown, $recommendation);", null)
        pendingMarkdownJson = null
        pendingRecommendationJson = null
        progressBar?.visibility = View.GONE
        emptyLayout?.visibility = View.GONE
        webView?.visibility = View.VISIBLE
    }

    private fun displayName(uri: Uri): String {
        return runCatching {
            requireContext().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
                }
        }.getOrNull() ?: uri.lastPathSegment ?: "SOP.md"
    }

    private fun showLoadingState() {
        progressBar?.visibility = View.VISIBLE
        emptyLayout?.visibility = View.GONE
        webView?.visibility = View.GONE
    }

    private fun showEmptyState() {
        progressBar?.visibility = View.GONE
        webView?.visibility = View.GONE
        emptyLayout?.visibility = View.VISIBLE
        emptyTitle?.setText(R.string.sop_file_not_selected)
        emptyHint?.setText(R.string.sop_file_privacy_hint)
        filenameView?.setText(R.string.sop_file_not_selected)
        reloadButton?.visibility = View.GONE
    }

    private fun showReadError() {
        progressBar?.visibility = View.GONE
        webView?.visibility = View.GONE
        emptyLayout?.visibility = View.VISIBLE
        emptyTitle?.setText(R.string.sop_read_failed)
        emptyHint?.setText(R.string.sop_file_privacy_hint)
        reloadButton?.visibility = View.VISIBLE
        Toast.makeText(requireContext(), R.string.sop_read_failed, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        loadVersion++
        webView?.let { current ->
            (current.parent as? ViewGroup)?.removeView(current)
            current.destroy()
        }
        webView = null
        progressBar = null
        emptyLayout = null
        emptyTitle = null
        emptyHint = null
        filenameView = null
        reloadButton = null
        templateReady = false
        pendingMarkdownJson = null
        pendingRecommendationJson = null
        super.onDestroyView()
    }
}
