package com.classproject.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var shield: ShieldEngine
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var btnHome: Button
    private lateinit var btnBack: Button
    private lateinit var btnForward: Button
    private lateinit var btnReload: Button
    private lateinit var urlInput: EditText
    private lateinit var btnShield: Button
    private lateinit var btnSettings: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var webView: WebView
    private lateinit var loadingBrandOverlay: LinearLayout
    private lateinit var loadingHostText: TextView

    private lateinit var homePanel: LinearLayout
    private lateinit var homeSearchCard: LinearLayout
    private lateinit var btnEnginePicker: Button
    private lateinit var homeSearchInput: EditText
    private lateinit var btnHomeGo: Button

    private lateinit var shieldOverlay: FrameLayout
    private lateinit var shieldCard: LinearLayout
    private lateinit var shieldBadgeText: TextView
    private lateinit var btnCloseShield: Button
    private lateinit var switchBlockTrackers: SwitchCompat
    private lateinit var switchHttpsOnly: SwitchCompat
    private lateinit var switchBlockScripts: SwitchCompat
    private lateinit var switchBlock3pCookies: SwitchCompat
    private lateinit var switchBlockExternal: SwitchCompat

    private lateinit var settingsOverlay: FrameLayout
    private lateinit var settingsCard: LinearLayout
    private lateinit var btnCloseSettings: Button
    private lateinit var btnSettingEngine: Button
    private lateinit var switchDesktopMode: SwitchCompat
    private lateinit var btnSettingZoom: Button
    private lateinit var btnClearData: Button
    private lateinit var btnCheckUpdates: Button

    private lateinit var crashPanel: LinearLayout
    private lateinit var crashText: TextView
    private lateinit var btnCopyCrash: Button
    private lateinit var btnDismissCrash: Button

    private lateinit var defaultUserAgent: String
    private var isPageLoading = false
    private var isOnHome = true
    private var hasLoadedAnyPage = false
    private var currentFullUrl: String? = null

    @Volatile
    private var currentPageHost: String? = null
    private var lastHttpBounceHost: String? = null
    private var lastHttpBounceTimeMs: Long = 0L

    private val hideLoadingTimeoutRunnable = Runnable {
        loadingBrandOverlay.visibility = View.GONE
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        shield = ShieldEngine(this)

        bindViews()
        styleMinimalSurfaces()
        setupCrashPanelIfNeeded()
        setupWebView()
        setupControls()
        setupHomePanel()
        setupShieldPanel()
        setupSettingsPanel()
        setupBackNavigation()

        if (savedInstanceState != null) {
            isOnHome = savedInstanceState.getBoolean(STATE_IS_ON_HOME, true)
            hasLoadedAnyPage = savedInstanceState.getBoolean(STATE_HAS_LOADED, false)
            currentFullUrl = savedInstanceState.getString(STATE_FULL_URL)
            if (hasLoadedAnyPage) {
                webView.restoreState(savedInstanceState)
            }
        } else if (crashPanel.visibility != View.VISIBLE) {
            checkForUpdates(manual = false)
        }

        if (isOnHome || !hasLoadedAnyPage) {
            showHome()
        } else {
            showWebView()
            if (!currentFullUrl.isNullOrBlank()) {
                urlInput.setText(formatDisplayUrl(currentFullUrl))
            }
        }
        updateEngineUi()
        updateShieldUi()
        updateNavButtons()
    }

    private fun bindViews() {
        btnHome = findViewById(R.id.btnHome)
        btnBack = findViewById(R.id.btnBack)
        btnForward = findViewById(R.id.btnForward)
        btnReload = findViewById(R.id.btnReload)
        urlInput = findViewById(R.id.urlInput)
        btnShield = findViewById(R.id.btnShield)
        btnSettings = findViewById(R.id.btnSettings)
        progressBar = findViewById(R.id.progressBar)
        webView = findViewById(R.id.webView)
        loadingBrandOverlay = findViewById(R.id.loadingBrandOverlay)
        loadingHostText = findViewById(R.id.loadingHostText)

        homePanel = findViewById(R.id.homePanel)
        homeSearchCard = findViewById(R.id.homeSearchCard)
        btnEnginePicker = findViewById(R.id.btnEnginePicker)
        homeSearchInput = findViewById(R.id.homeSearchInput)
        btnHomeGo = findViewById(R.id.btnHomeGo)

        shieldOverlay = findViewById(R.id.shieldOverlay)
        shieldCard = findViewById(R.id.shieldCard)
        shieldBadgeText = findViewById(R.id.shieldBadgeText)
        btnCloseShield = findViewById(R.id.btnCloseShield)
        switchBlockTrackers = findViewById(R.id.switchBlockTrackers)
        switchHttpsOnly = findViewById(R.id.switchHttpsOnly)
        switchBlockScripts = findViewById(R.id.switchBlockScripts)
        switchBlock3pCookies = findViewById(R.id.switchBlock3pCookies)
        switchBlockExternal = findViewById(R.id.switchBlockExternal)

        settingsOverlay = findViewById(R.id.settingsOverlay)
        settingsCard = findViewById(R.id.settingsCard)
        btnCloseSettings = findViewById(R.id.btnCloseSettings)
        btnSettingEngine = findViewById(R.id.btnSettingEngine)
        switchDesktopMode = findViewById(R.id.switchDesktopMode)
        btnSettingZoom = findViewById(R.id.btnSettingZoom)
        btnClearData = findViewById(R.id.btnClearData)
        btnCheckUpdates = findViewById(R.id.btnCheckUpdates)

        crashPanel = findViewById(R.id.crashPanel)
        crashText = findViewById(R.id.crashText)
        btnCopyCrash = findViewById(R.id.btnCopyCrash)
        btnDismissCrash = findViewById(R.id.btnDismissCrash)
    }

    private fun styleMinimalSurfaces() {
        val surfaceColor = ContextCompat.getColor(this, R.color.bg_surface)
        val elevatedColor = ContextCompat.getColor(this, R.color.bg_elevated)
        val borderColor = ContextCompat.getColor(this, R.color.border_subtle)
        val whiteColor = ContextCompat.getColor(this, R.color.text_primary)

        urlInput.background = makeRoundedBox(elevatedColor, borderColor, 10f)
        btnShield.background = makeRoundedBox(elevatedColor, borderColor, 10f)
        btnSettings.background = makeRoundedBox(elevatedColor, borderColor, 10f)
        homeSearchCard.background = makeRoundedBox(elevatedColor, borderColor, 14f)
        btnEnginePicker.background = makeRoundedBox(surfaceColor, borderColor, 10f)
        btnHomeGo.background = makeRoundedBox(whiteColor, whiteColor, 10f)

        shieldCard.background = makeRoundedBox(surfaceColor, borderColor, 14f)
        settingsCard.background = makeRoundedBox(surfaceColor, borderColor, 14f)
        btnSettingEngine.background = makeRoundedBox(elevatedColor, borderColor, 10f)
        btnSettingZoom.background = makeRoundedBox(elevatedColor, borderColor, 10f)
        btnClearData.background = makeRoundedBox(elevatedColor, borderColor, 10f)
        btnCheckUpdates.background = makeRoundedBox(whiteColor, whiteColor, 10f)
    }

    private fun makeRoundedBox(fillColor: Int, strokeColor: Int, radiusDp: Float): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(fillColor)
            setStroke((1 * density).toInt().coerceAtLeast(1), strokeColor)
        }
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
        webView.setBackgroundColor(Color.BLACK)
        val settings = webView.settings
        defaultUserAgent = settings.userAgentString
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }

        CookieManager.getInstance().setAcceptCookie(true)
        applyShieldAndBrowserSettings()

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val requestHost = request.url.host
                if (shield.shouldBlockTrackerHost(requestHost, currentPageHost)) {
                    shield.incrementBlockedCount()
                    runOnUiThread { updateShieldUi() }
                    return shield.emptyBlockedResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                val scheme = uri.scheme?.lowercase() ?: ""

                if (scheme == "http") {
                    if (shield.httpsOnly && request.isForMainFrame) {
                        val host = uri.host ?: ""
                        val now = System.currentTimeMillis()
                        val bounced = (host == lastHttpBounceHost && (now - lastHttpBounceTimeMs) < 2500L)
                        if (bounced) {
                            Toast.makeText(
                                this@MainActivity,
                                "Site lacks HTTPS. Turn off HTTPS-Only in Quin Shield to open HTTP.",
                                Toast.LENGTH_LONG
                            ).show()
                            return true
                        }
                        lastHttpBounceHost = host
                        lastHttpBounceTimeMs = now
                        val upgraded = uri.buildUpon().scheme("https").build().toString()
                        currentPageHost = host
                        view.loadUrl(upgraded)
                        return true
                    }
                    return false
                }

                if (scheme == "https") {
                    return false
                }

                if (shield.blockExternalApps) {
                    Toast.makeText(
                        this@MainActivity,
                        "Shield blocked external link ($scheme://)",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    } catch (_: Exception) {
                        Toast.makeText(
                            this@MainActivity,
                            "No app found for $scheme://",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                isPageLoading = true
                hasLoadedAnyPage = true
                currentFullUrl = url
                btnReload.text = "✕"
                currentPageHost = url?.let { Uri.parse(it).host }

                if (!isOnHome) {
                    showLoadingBrand(url)
                    if (!urlInput.hasFocus()) {
                        urlInput.setText(formatDisplayUrl(url))
                    }
                }
                updateNavButtons()
            }

            override fun onPageCommitVisible(view: WebView, url: String?) {
                super.onPageCommitVisible(view, url)
                hideLoadingBrand()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                isPageLoading = false
                currentFullUrl = url
                btnReload.text = "↻"
                currentPageHost = url?.let { Uri.parse(it).host }
                hideLoadingBrand()
                if (!isOnHome && !urlInput.hasFocus()) {
                    urlInput.setText(formatDisplayUrl(url))
                }
                updateNavButtons()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (!isOnHome && newProgress in 1..99) {
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = newProgress
                    if (newProgress >= 60) {
                        hideLoadingBrand()
                    }
                } else {
                    progressBar.visibility = View.GONE
                    hideLoadingBrand()
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applyShieldAndBrowserSettings() {
        val settings = webView.settings
        settings.javaScriptEnabled = !shield.blockScripts
        settings.mixedContentMode = if (shield.httpsOnly) {
            WebSettings.MIXED_CONTENT_NEVER_ALLOW
        } else {
            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        settings.userAgentString = if (shield.desktopMode) DESKTOP_USER_AGENT else defaultUserAgent
        settings.textZoom = shield.textZoom
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, !shield.blockThirdPartyCookies)
    }

    private fun setupControls() {
        btnHome.setOnClickListener {
            shieldOverlay.visibility = View.GONE
            settingsOverlay.visibility = View.GONE
            showHome()
        }

        btnBack.setOnClickListener {
            if (!isOnHome) {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    showHome()
                }
            }
        }

        btnForward.setOnClickListener {
            if (isOnHome && hasLoadedAnyPage) {
                showWebView()
            } else if (!isOnHome && webView.canGoForward()) {
                webView.goForward()
            }
        }

        btnReload.setOnClickListener {
            if (isOnHome) return@setOnClickListener
            if (isPageLoading) {
                webView.stopLoading()
                hideLoadingBrand()
            } else {
                webView.reload()
            }
        }

        btnShield.setOnClickListener {
            settingsOverlay.visibility = View.GONE
            if (shieldOverlay.visibility == View.VISIBLE) {
                shieldOverlay.visibility = View.GONE
            } else {
                updateShieldUi()
                shieldOverlay.visibility = View.VISIBLE
            }
        }

        btnSettings.setOnClickListener {
            shieldOverlay.visibility = View.GONE
            if (settingsOverlay.visibility == View.VISIBLE) {
                settingsOverlay.visibility = View.GONE
            } else {
                updateSettingsUi()
                settingsOverlay.visibility = View.VISIBLE
            }
        }

        urlInput.setOnFocusChangeListener { _, hasFocus ->
            if (!isOnHome) {
                if (hasFocus && !currentFullUrl.isNullOrBlank()) {
                    urlInput.setText(currentFullUrl)
                    urlInput.selectAll()
                } else if (!hasFocus) {
                    urlInput.setText(formatDisplayUrl(currentFullUrl))
                }
            }
        }

        urlInput.setOnEditorActionListener { _, actionId, event ->
            if (isGoKey(actionId, event)) {
                loadFromInput(urlInput.text.toString())
                true
            } else {
                false
            }
        }
    }

    private fun setupHomePanel() {
        btnEnginePicker.setOnClickListener { view ->
            showEnginePickerMenu(view)
        }

        btnHomeGo.setOnClickListener {
            loadFromInput(homeSearchInput.text.toString())
        }

        homeSearchInput.setOnEditorActionListener { _, actionId, event ->
            if (isGoKey(actionId, event)) {
                loadFromInput(homeSearchInput.text.toString())
                true
            } else {
                false
            }
        }
    }

    private fun showEnginePickerMenu(anchor: View) {
        val popup = PopupMenu(this, anchor)
        ShieldEngine.SEARCH_ENGINES.forEachIndexed { index, engine ->
            val current = shield.selectedSearchEngineId == engine.id
            val label = if (current) "✓ ${engine.name}" else "   ${engine.name}"
            popup.menu.add(0, index, index, label)
        }
        popup.setOnMenuItemClickListener { item ->
            val chosen = ShieldEngine.SEARCH_ENGINES.getOrNull(item.itemId) ?: return@setOnMenuItemClickListener false
            shield.selectedSearchEngineId = chosen.id
            updateEngineUi()
            true
        }
        popup.show()
    }

    private fun updateEngineUi() {
        val engine = shield.getSelectedSearchEngine()
        btnEnginePicker.text = "${engine.shortLabel} ▾"
        btnSettingEngine.text = "Search Engine: ${engine.name} ▾"
    }

    private fun setupShieldPanel() {
        shieldOverlay.setOnClickListener {
            shieldOverlay.visibility = View.GONE
        }
        btnCloseShield.setOnClickListener {
            shieldOverlay.visibility = View.GONE
        }

        switchBlockTrackers.isChecked = shield.blockTrackers
        switchHttpsOnly.isChecked = shield.httpsOnly
        switchBlockScripts.isChecked = shield.blockScripts
        switchBlock3pCookies.isChecked = shield.blockThirdPartyCookies
        switchBlockExternal.isChecked = shield.blockExternalApps

        switchBlockTrackers.setOnCheckedChangeListener { _, isChecked ->
            shield.blockTrackers = isChecked
            updateShieldUi()
            if (!isOnHome) webView.reload()
        }

        switchHttpsOnly.setOnCheckedChangeListener { _, isChecked ->
            shield.httpsOnly = isChecked
            applyShieldAndBrowserSettings()
            updateShieldUi()
        }

        switchBlockScripts.setOnCheckedChangeListener { _, isChecked ->
            shield.blockScripts = isChecked
            applyShieldAndBrowserSettings()
            updateShieldUi()
            if (!isOnHome) webView.reload()
        }

        switchBlock3pCookies.setOnCheckedChangeListener { _, isChecked ->
            shield.blockThirdPartyCookies = isChecked
            applyShieldAndBrowserSettings()
            updateShieldUi()
        }

        switchBlockExternal.setOnCheckedChangeListener { _, isChecked ->
            shield.blockExternalApps = isChecked
            updateShieldUi()
        }
    }

    private fun setupSettingsPanel() {
        settingsOverlay.setOnClickListener {
            settingsOverlay.visibility = View.GONE
        }
        btnCloseSettings.setOnClickListener {
            settingsOverlay.visibility = View.GONE
        }

        btnSettingEngine.setOnClickListener { view ->
            showEnginePickerMenu(view)
        }

        switchDesktopMode.isChecked = shield.desktopMode
        switchDesktopMode.setOnCheckedChangeListener { _, isChecked ->
            shield.desktopMode = isChecked
            applyShieldAndBrowserSettings()
            if (!isOnHome) webView.reload()
        }

        btnSettingZoom.setOnClickListener { view ->
            val popup = PopupMenu(this, view)
            ShieldEngine.ZOOM_OPTIONS.forEachIndexed { index, zoom ->
                val current = shield.textZoom == zoom
                val label = if (current) "✓ $zoom%" else "   $zoom%"
                popup.menu.add(0, index, index, label)
            }
            popup.setOnMenuItemClickListener { item ->
                val chosen = ShieldEngine.ZOOM_OPTIONS.getOrNull(item.itemId) ?: return@setOnMenuItemClickListener false
                shield.textZoom = chosen
                applyShieldAndBrowserSettings()
                updateSettingsUi()
                true
            }
            popup.show()
        }

        btnClearData.setOnClickListener {
            webView.stopLoading()
            webView.clearCache(true)
            webView.clearHistory()
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            hasLoadedAnyPage = false
            currentFullUrl = null
            shield.resetBlockedCount()
            settingsOverlay.visibility = View.GONE
            showHome()
            updateShieldUi()
            Toast.makeText(this, "All cookies, cache & history cleared", Toast.LENGTH_SHORT).show()
        }

        btnCheckUpdates.setOnClickListener {
            settingsOverlay.visibility = View.GONE
            Toast.makeText(this, "Checking for updates…", Toast.LENGTH_SHORT).show()
            checkForUpdates(manual = true)
        }

        updateSettingsUi()
    }

    private fun updateSettingsUi() {
        updateEngineUi()
        btnSettingZoom.text = "Page Text Size: ${shield.textZoom}% ▾"
        val version = UpdateChecker.getCurrentVersionName(this)
        btnCheckUpdates.text = "Check for Updates (v$version)"
    }

    private fun updateShieldUi() {
        val active = shield.isAnyShieldActive()
        val count = shield.getBlockedCount()
        val green = ContextCompat.getColor(this, R.color.shield_active)
        val red = ContextCompat.getColor(this, R.color.shield_warning)

        btnShield.text = "🛡 $count"
        btnShield.setTextColor(if (active) green else red)

        shieldBadgeText.text = if (active) "ON · $count" else "OFF"
        shieldBadgeText.setTextColor(if (active) green else red)
    }

    private fun checkForUpdates(manual: Boolean) {
        UpdateChecker.checkLatestRelease(this) { result ->
            if (isFinishing || isDestroyed) return@checkLatestRelease

            when (result) {
                is UpdateCheckResult.UpdateAvailable -> {
                    AlertDialog.Builder(this)
                        .setTitle("Update Ready (v${result.latestVersion})")
                        .setMessage(
                            "A new version of Quin is ready to install.\n\n" +
                                "Installed: v${result.currentVersion}\n" +
                                "Latest: v${result.latestVersion}"
                        )
                        .setPositiveButton("Download Update") { _, _ ->
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.downloadUrl)))
                            } catch (_: Exception) {
                                openUrl(result.downloadUrl)
                            }
                        }
                        .setNegativeButton("Later", null)
                        .show()
                }
                is UpdateCheckResult.UpToDate -> {
                    if (manual) {
                        Toast.makeText(
                            this,
                            "Quin v${result.currentVersion} is up to date",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                is UpdateCheckResult.Error -> {
                    if (manual) {
                        Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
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
                if (shieldOverlay.visibility == View.VISIBLE) {
                    shieldOverlay.visibility = View.GONE
                    return
                }
                if (settingsOverlay.visibility == View.VISIBLE) {
                    settingsOverlay.visibility = View.GONE
                    return
                }
                if (!isOnHome) {
                    if (webView.canGoBack()) {
                        webView.goBack()
                    } else {
                        showHome()
                    }
                    return
                }
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
            }
        })
    }

    private fun isGoKey(actionId: Int, event: KeyEvent?): Boolean {
        return actionId == EditorInfo.IME_ACTION_GO ||
            actionId == EditorInfo.IME_ACTION_DONE ||
            actionId == EditorInfo.IME_ACTION_SEARCH ||
            (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
    }

    private fun loadFromInput(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return

        val engine = shield.getSelectedSearchEngine()
        val targetUrl = when {
            trimmed.startsWith("http://", ignoreCase = true) -> {
                if (shield.httpsOnly) "https://${trimmed.substring(7)}" else trimmed
            }
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            !trimmed.contains(" ") &&
                (trimmed.contains(".") || trimmed.startsWith("localhost", ignoreCase = true)) ->
                "https://$trimmed"
            else -> "${engine.queryPrefix}${Uri.encode(trimmed)}"
        }
        openUrl(targetUrl)
    }

    private fun openUrl(url: String) {
        hideKeyboard()
        shieldOverlay.visibility = View.GONE
        settingsOverlay.visibility = View.GONE
        currentFullUrl = url
        currentPageHost = Uri.parse(url).host
        showWebView()
        showLoadingBrand(url)
        webView.requestFocus()
        urlInput.setText(formatDisplayUrl(url))
        webView.loadUrl(url)
    }

    private fun showLoadingBrand(url: String?) {
        loadingHostText.text = formatDisplayUrl(url)
        loadingBrandOverlay.visibility = View.VISIBLE
        mainHandler.removeCallbacks(hideLoadingTimeoutRunnable)
        mainHandler.postDelayed(hideLoadingTimeoutRunnable, 3500L)
    }

    private fun hideLoadingBrand() {
        mainHandler.removeCallbacks(hideLoadingTimeoutRunnable)
        loadingBrandOverlay.visibility = View.GONE
    }

    private fun formatDisplayUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        val host = Uri.parse(url).host
        return if (!host.isNullOrBlank()) {
            host.removePrefix("www.")
        } else {
            url
        }
    }

    private fun showHome() {
        isOnHome = true
        hideLoadingBrand()
        homePanel.visibility = View.VISIBLE
        webView.visibility = View.GONE
        progressBar.visibility = View.GONE
        urlInput.setText("")
        homeSearchInput.setText("")
        updateNavButtons()
    }

    private fun showWebView() {
        isOnHome = false
        homePanel.visibility = View.GONE
        webView.visibility = View.VISIBLE
        updateNavButtons()
    }

    private fun updateNavButtons() {
        val canBack = !isOnHome
        val canForward = if (isOnHome) hasLoadedAnyPage else webView.canGoForward()
        val canReload = !isOnHome

        btnBack.isEnabled = canBack
        btnBack.alpha = if (canBack) 1.0f else 0.35f

        btnForward.isEnabled = canForward
        btnForward.alpha = if (canForward) 1.0f else 0.35f

        btnReload.isEnabled = canReload
        btnReload.alpha = if (canReload) 1.0f else 0.35f
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_IS_ON_HOME, isOnHome)
        outState.putBoolean(STATE_HAS_LOADED, hasLoadedAnyPage)
        outState.putString(STATE_FULL_URL, currentFullUrl)
        if (hasLoadedAnyPage) {
            webView.saveState(outState)
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val STATE_IS_ON_HOME = "state_is_on_home"
        private const val STATE_HAS_LOADED = "state_has_loaded"
        private const val STATE_FULL_URL = "state_full_url"
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
