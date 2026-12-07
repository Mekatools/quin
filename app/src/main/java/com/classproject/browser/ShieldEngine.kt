package com.classproject.browser

import android.content.Context
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

data class SearchEngine(
    val id: String,
    val shortLabel: String,
    val name: String,
    val queryPrefix: String
)

class ShieldEngine(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val blockedCounter = AtomicInteger(0)

    var blockTrackers: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_TRACKERS, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_TRACKERS, value).apply()

    var httpsOnly: Boolean
        get() = prefs.getBoolean(KEY_HTTPS_ONLY, true)
        set(value) = prefs.edit().putBoolean(KEY_HTTPS_ONLY, value).apply()

    var blockScripts: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SCRIPTS, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_SCRIPTS, value).apply()

    var blockThirdPartyCookies: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_3P_COOKIES, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_3P_COOKIES, value).apply()

    var blockExternalApps: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_EXTERNAL, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_EXTERNAL, value).apply()

    var selectedSearchEngineId: String
        get() = prefs.getString(KEY_SEARCH_ENGINE, "duckduckgo") ?: "duckduckgo"
        set(value) = prefs.edit().putString(KEY_SEARCH_ENGINE, value).apply()

    var desktopMode: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_MODE, value).apply()

    var textZoom: Int
        get() = prefs.getInt(KEY_TEXT_ZOOM, 100)
        set(value) = prefs.edit().putInt(KEY_TEXT_ZOOM, value).apply()

    fun getSelectedSearchEngine(): SearchEngine {
        val currentId = selectedSearchEngineId
        return SEARCH_ENGINES.firstOrNull { it.id == currentId } ?: SEARCH_ENGINES.first()
    }

    fun isAnyShieldActive(): Boolean {
        return blockTrackers || httpsOnly || blockScripts || blockThirdPartyCookies || blockExternalApps
    }

    fun getBlockedCount(): Int = blockedCounter.get()

    fun incrementBlockedCount(): Int = blockedCounter.incrementAndGet()

    fun resetBlockedCount() {
        blockedCounter.set(0)
    }

    fun shouldBlockTrackerHost(requestHost: String?, pageHost: String?): Boolean {
        if (!blockTrackers) return false
        val host = requestHost?.lowercase(Locale.US)?.trimEnd('.') ?: return false
        if (host.isEmpty()) return false

        val cleanPageHost = pageHost?.lowercase(Locale.US)?.trimEnd('.')
        if (cleanPageHost != null && host == cleanPageHost) {
            return false
        }

        var candidate = host
        while (candidate.isNotEmpty()) {
            if (TRACKER_DOMAINS.contains(candidate)) {
                return true
            }
            val dotIndex = candidate.indexOf('.')
            if (dotIndex < 0) break
            candidate = candidate.substring(dotIndex + 1)
        }
        return false
    }

    fun emptyBlockedResponse(): WebResourceResponse {
        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
    }

    companion object {
        private const val PREFS_NAME = "quin_prefs"
        private const val KEY_BLOCK_TRACKERS = "shield_block_trackers"
        private const val KEY_HTTPS_ONLY = "shield_https_only"
        private const val KEY_BLOCK_SCRIPTS = "shield_block_scripts"
        private const val KEY_BLOCK_3P_COOKIES = "shield_block_3p_cookies"
        private const val KEY_BLOCK_EXTERNAL = "shield_block_external"
        private const val KEY_SEARCH_ENGINE = "search_engine_id"
        private const val KEY_DESKTOP_MODE = "setting_desktop_mode"
        private const val KEY_TEXT_ZOOM = "setting_text_zoom"

        val ZOOM_OPTIONS = listOf(85, 100, 115, 130)

        val SEARCH_ENGINES = listOf(
            SearchEngine("duckduckgo", "DDG", "DuckDuckGo", "https://duckduckgo.com/?q="),
            SearchEngine("google", "GGL", "Google", "https://www.google.com/search?q="),
            SearchEngine("brave", "BRV", "Brave", "https://search.brave.com/search?q="),
            SearchEngine("startpage", "STP", "Startpage", "https://www.startpage.com/sp/search?q="),
            SearchEngine("bing", "BNG", "Bing", "https://www.bing.com/search?q="),
            SearchEngine("wikipedia", "WIK", "Wikipedia", "https://en.wikipedia.org/w/index.php?search=")
        )

        private val TRACKER_DOMAINS = hashSetOf(
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "google-analytics.com",
            "googletagmanager.com",
            "googletagservices.com",
            "adservice.google.com",
            "pagead2.googlesyndication.com",
            "connect.facebook.net",
            "pixel.facebook.com",
            "an.facebook.com",
            "ads-twitter.com",
            "ads.twitter.com",
            "analytics.twitter.com",
            "analytics.tiktok.com",
            "ads.tiktok.com",
            "sc-static.net",
            "tr.snapchat.com",
            "amazon-adsystem.com",
            "aax.amazon-adsystem.com",
            "taboola.com",
            "outbrain.com",
            "criteo.com",
            "criteo.net",
            "adnxs.com",
            "pubmatic.com",
            "rubiconproject.com",
            "openx.net",
            "casalemedia.com",
            "adsrvr.org",
            "scorecardresearch.com",
            "quantserve.com",
            "hotjar.com",
            "mixpanel.com",
            "amplitude.com",
            "segment.io",
            "segment.com",
            "chartbeat.com",
            "moatads.com",
            "demdex.net",
            "omtrdc.net",
            "2o7.net",
            "bat.bing.com",
            "clarity.ms",
            "appsflyer.com",
            "adjust.com",
            "branch.io",
            "bugsnag.com",
            "sentry.io",
            "newrelic.com",
            "nr-data.net",
            "adcolony.com",
            "applovin.com",
            "unityads.unity3d.com",
            "chartboost.com",
            "inmobi.com",
            "media.net",
            "bidswitch.net",
            "sharethrough.com",
            "smartadserver.com",
            "tapad.com",
            "yieldmo.com",
            "zemanta.com",
            "krxd.net",
            "bluekai.com",
            "rlcdn.com",
            "mathtag.com",
            "turn.com",
            "advertising.com",
            "adform.net",
            "liadm.com",
            "id5-sync.com"
        )
    }
}
