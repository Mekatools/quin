package com.classproject.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var btnBack: Button
    private lateinit var btnForward: Button
    private lateinit var btnReload: Button
    private lateinit var urlInput: EditText
    private lateinit var btnGo: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView

    private lateinit var crashPanel: LinearLayout
    private lateinit var crashText: TextView
    private lateinit var btnCopyCrash: Button
    private lateinit var btnDismissCrash: Button

    private var isPageLoading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnBack = findViewById(R.id.btnBack)
        btnForward = findViewById(R.id.btnForward)
        btnReload = findViewById(R.id.btnReload)
        urlInput = findViewById(R.id.urlInput)
        btnGo = findViewById(R.id.btnGo)
        progressBar = findViewById(R.id.progressBar)
        webView = findViewById(R.id.webView)

        crashPanel = findViewById(R.id.crashPanel)
        crashText = findViewById(R.id.crashText)
        btnCopyCrash = findViewById(R.id.btnCopyCrash)
        btnDismissCrash = findViewById(R.id.btnDismissCrash)

        setupCrashPanelIfNeeded()
        setupWebView()
        setupControls()
        setupBackNavigation()

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl(HOME_URL)
        }
        updateNavButtons()
    }

    private fun setupCrashPanelIfNeeded() {
        val lastCrash = BrowserApp.getCrashReport(this)
        if (!lastCrash.isNullOrBlank()) {
            crashText.text = lastCrash
            crashPanel.visibility = View.VISIBLE
        }

        btnCopyCrash.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Crash Report", crashText.text))
            Toast.makeText(this, "Crash report copied!", Toast.LENGTH_SHORT).show()
        }

        btnDismissCrash.setOnClickListener {
            BrowserApp.clearCrashReport(this)
            crashPanel.visibility = View.GONE
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, false)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val scheme = request.url.scheme?.lowercase() ?: ""
                if (scheme == "http" || scheme == "https") {
                    return false
                }
                Toast.makeText(
                    this@MainActivity,
                    "Blocked external link ($scheme://)",
                    Toast.LENGTH_SHORT
                ).show()
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                isPageLoading = true
                btnReload.text = "✕"
                if (!url.isNullOrBlank() && !urlInput.hasFocus()) {
                    urlInput.setText(url)
                }
                updateNavButtons()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                isPageLoading = false
                btnReload.text = "↻"
                if (!url.isNullOrBlank() && !urlInput.hasFocus()) {
                    urlInput.setText(url)
                }
                updateNavButtons()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (newProgress in 1..99) {
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = newProgress
                } else {
                    progressBar.visibility = View.GONE
                }
            }
        }
    }

    private fun setupControls() {
        btnBack.setOnClickListener {
            if (webView.canGoBack()) {
                webView.goBack()
            }
        }

        btnForward.setOnClickListener {
            if (webView.canGoForward()) {
                webView.goForward()
            }
        }

        btnReload.setOnClickListener {
            if (isPageLoading) {
                webView.stopLoading()
            } else {
                webView.reload()
            }
        }

        btnGo.setOnClickListener {
            loadFromInput(urlInput.text.toString())
        }

        urlInput.setOnEditorActionListener { _, actionId, event ->
            val isGoKey = actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                actionId == EditorInfo.IME_ACTION_SEARCH ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            if (isGoKey) {
                loadFromInput(urlInput.text.toString())
                true
            } else {
                false
            }
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (crashPanel.visibility == View.VISIBLE) {
                    BrowserApp.clearCrashReport(this@MainActivity)
                    crashPanel.visibility = View.GONE
                    return
                }
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun loadFromInput(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return

        hideKeyboard()
        webView.requestFocus()

        val targetUrl = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            !trimmed.contains(" ") &&
                (trimmed.contains(".") || trimmed.startsWith("localhost", ignoreCase = true)) ->
                "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${Uri.encode(trimmed)}"
        }
        webView.loadUrl(targetUrl)
    }

    private fun updateNavButtons() {
        val canBack = webView.canGoBack()
        val canForward = webView.canGoForward()
        btnBack.isEnabled = canBack
        btnBack.alpha = if (canBack) 1.0f else 0.4f
        btnForward.isEnabled = canForward
        btnForward.alpha = if (canForward) 1.0f else 0.4f
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(urlInput.windowToken, 0)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onDestroy() {
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val HOME_URL = "https://duckduckgo.com"
    }
}
