package com.regieren.ai

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.MimeTypeMap
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var loadingView: View
    private lateinit var errorView: View
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var hasLoadedWorkspace = false

    private val filePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uris = if (result.resultCode == RESULT_OK) {
            WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        } else null
        fileCallback?.onReceiveValue(uris)
        fileCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        loadingView = findViewById(R.id.loadingView)
        errorView = findViewById(R.id.errorView)

        val workspaceUrl = BuildConfig.REGIEREN_SERVER_URL.trim().trimEnd('/')
        if (!workspaceUrl.startsWith("https://") || workspaceUrl.contains("regieren.example.com")) {
            showError(getString(R.string.configuration_title), getString(R.string.configuration_message))
            findViewById<View>(R.id.retryButton).setOnClickListener { recreate() }
            findViewById<View>(R.id.browserButton).visibility = View.GONE
            return
        }

        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = true
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)
            allowFileAccess = false
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = "$userAgentString RegierenAI-Android/1.0"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            webView.settings.safeBrowsingEnabled = true
        }

        swipeRefresh.setColorSchemeColors(0xFFFFFFFF.toInt())
        swipeRefresh.setProgressBackgroundColorSchemeColor(0xFF202020.toInt())
        swipeRefresh.setOnRefreshListener {
            if (isOnline()) webView.reload() else showOffline()
        }
        webView.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            swipeRefresh.isEnabled = scrollY == 0
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback ?: return false
                return try {
                    val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        type = "image/*"
                        addCategory(Intent.CATEGORY_OPENABLE)
                    }
                    filePicker.launch(intent)
                    true
                } catch (_: ActivityNotFoundException) {
                    fileCallback = null
                    Toast.makeText(this@MainActivity, "No file picker is available", Toast.LENGTH_SHORT).show()
                    false
                }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url ?: return false
                val workspaceHost = workspaceUrl.toUri().host
                if ((url.scheme == "https" || url.scheme == "http") && url.host == workspaceHost) return false
                openExternal(url)
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!hasLoadedWorkspace) loadingView.visibility = View.VISIBLE
                errorView.visibility = View.GONE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                hasLoadedWorkspace = true
                loadingView.visibility = View.GONE
                errorView.visibility = View.GONE
                webView.visibility = View.VISIBLE
                swipeRefresh.isRefreshing = false
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                if (request?.isForMainFrame == true) showOffline()
            }

            override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                if (view !== webView) return false
                webView.destroy()
                showError(getString(R.string.offline_title), "The workspace renderer stopped unexpectedly. Tap Try again to reopen Regieren AI.")
                return true
            }
        }

        webView.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            handleDownload(url, userAgent, contentDisposition, mimeType)
        })

        findViewById<View>(R.id.retryButton).setOnClickListener { loadWorkspace(workspaceUrl) }
        findViewById<View>(R.id.browserButton).setOnClickListener { openExternal(workspaceUrl.toUri()) }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            loadWorkspace(workspaceUrl)
        }
    }

    private fun loadWorkspace(url: String) {
        if (!isOnline()) {
            showOffline()
            return
        }
        errorView.visibility = View.GONE
        loadingView.visibility = View.VISIBLE
        webView.visibility = View.VISIBLE
        if (hasLoadedWorkspace) webView.reload() else webView.loadUrl(url)
    }

    private fun showOffline() {
        swipeRefresh.isRefreshing = false
        showError(getString(R.string.offline_title), getString(R.string.offline_message))
    }

    private fun showError(title: String, message: String) {
        loadingView.visibility = View.GONE
        webView.visibility = View.GONE
        errorView.visibility = View.VISIBLE
        findViewById<TextView>(R.id.errorTitle).text = title
        findViewById<TextView>(R.id.errorMessage).text = message
    }

    private fun handleDownload(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?) {
        when {
            url.startsWith("data:") -> saveDataUrl(url, contentDisposition, mimeType)
            url.startsWith("blob:") -> {
                val script = """
                    (async () => {
                      try {
                        const response = await fetch(${JSONObject.quote(url)});
                        const blob = await response.blob();
                        return await new Promise((resolve, reject) => {
                          const reader = new FileReader();
                          reader.onload = () => resolve(reader.result);
                          reader.onerror = reject;
                          reader.readAsDataURL(blob);
                        });
                      } catch (_) { return ""; }
                    })()
                """.trimIndent()
                webView.evaluateJavascript(script) { encoded ->
                    try {
                        val dataUrl = JSONArray("[$encoded]").getString(0)
                        if (dataUrl.startsWith("data:")) saveDataUrl(dataUrl, contentDisposition, mimeType)
                        else Toast.makeText(this, "This download is no longer available", Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {
                        Toast.makeText(this, "Could not read the generated file", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            url.startsWith("https://") || url.startsWith("http://") -> try {
                val request = DownloadManager.Request(url.toUri()).apply {
                    setMimeType(mimeType)
                    addRequestHeader("User-Agent", userAgent)
                    addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url))
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, contentDisposition, mimeType))
                    setTitle("Regieren AI")
                    setDescription("Saving your generated file")
                }
                getSystemService(DownloadManager::class.java).enqueue(request)
                Toast.makeText(this, "Download started", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                openExternal(url.toUri())
            }
            else -> openExternal(url.toUri())
        }
    }

    private fun saveDataUrl(dataUrl: String, contentDisposition: String?, mimeType: String?) {
        try {
            val comma = dataUrl.indexOf(',')
            require(comma > 0 && dataUrl.substring(0, comma).endsWith(";base64"))
            val resolvedMime = dataUrl.substring(5, comma).substringBefore(';').ifBlank { mimeType ?: "application/octet-stream" }
            val bytes = Base64.decode(dataUrl.substring(comma + 1), Base64.DEFAULT)
            val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolvedMime) ?: "bin"
            val filename = if (contentDisposition?.contains("filename=") == true) {
                URLUtil.guessFileName("", contentDisposition, resolvedMime)
            } else "regieren-${System.currentTimeMillis()}.$extension"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                    put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Regieren AI")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                    ?: error("Could not create download")
                contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Could not open download")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
            } else {
                val directory = File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Regieren AI").apply { mkdirs() }
                File(directory, filename).outputStream().use { it.write(bytes) }
            }
            Toast.makeText(this, getString(R.string.download_complete), Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Could not save the generated file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No application can open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isOnline(): Boolean {
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized) webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        fileCallback?.onReceiveValue(null)
        fileCallback = null
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.webChromeClient = null
            webView.destroy()
        }
        super.onDestroy()
    }
}
