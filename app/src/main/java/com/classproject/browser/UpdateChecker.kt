package com.classproject.browser

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val downloadUrl: String
    ) : UpdateCheckResult()

    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object UpdateChecker {

    fun getCurrentVersionName(context: Context): String {
        return try {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
        } catch (_: Exception) {
            "0.0.0"
        }
    }

    fun checkLatestRelease(context: Context, onResult: (UpdateCheckResult) -> Unit) {
        val repo = try {
            context.getString(R.string.github_repo).trim()
        } catch (_: Exception) {
            ""
        }
        val currentVersion = getCurrentVersionName(context)
        val mainHandler = Handler(Looper.getMainLooper())

        if (repo.isBlank() || !repo.contains("/")) {
            mainHandler.post {
                onResult(UpdateCheckResult.Error("Update source not configured in this build."))
            }
            return
        }

        thread(start = true) {
            var connection: HttpURLConnection? = null
            try {
                val apiUrl = URL("https://api.github.com/repos/$repo/releases/latest")
                connection = (apiUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "QuinBrowser-Android")
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    mainHandler.post {
                        onResult(UpdateCheckResult.Error("Could not reach releases (HTTP $code)."))
                    }
                    return@thread
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").trim()
                val cleanLatest = tagName.removePrefix("v").removePrefix("V")
                val fallbackPageUrl = json.optString(
                    "html_url",
                    "https://github.com/$repo/releases/latest"
                )

                var apkUrl = fallbackPageUrl
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        val url = asset.optString("browser_download_url", "")
                        if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                            apkUrl = url
                            break
                        }
                    }
                }

                val result = if (cleanLatest.isNotBlank() && isNewerVersion(cleanLatest, currentVersion)) {
                    UpdateCheckResult.UpdateAvailable(
                        currentVersion = currentVersion,
                        latestVersion = cleanLatest,
                        downloadUrl = apkUrl
                    )
                } else {
                    UpdateCheckResult.UpToDate(currentVersion)
                }
                mainHandler.post { onResult(result) }
            } catch (e: Exception) {
                mainHandler.post {
                    onResult(UpdateCheckResult.Error(e.message ?: "Network error"))
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val remoteParts = parseNumericParts(remote)
        val currentParts = parseNumericParts(current)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private fun parseNumericParts(version: String): List<Int> {
        val core = version.substringBefore('-').trim()
        return core.split('.').map { it.toIntOrNull() ?: 0 }
    }
}
