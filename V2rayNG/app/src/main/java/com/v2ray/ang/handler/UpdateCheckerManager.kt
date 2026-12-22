package com.v2ray.ang.handler

import android.os.Build
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.dto.GitHubRelease
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.extension.concatUrl
import com.v2ray.ang.util.HttpUtil
import com.v2ray.ang.util.JsonUtil
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.TimeZone

object UpdateCheckerManager {
    suspend fun checkForUpdate(includePreRelease: Boolean = false): CheckUpdateResult = withContext(Dispatchers.IO) {
        val url = if (includePreRelease) {
            AppConfig.APP_API_URL
        } else {
            AppConfig.APP_API_URL.concatUrl("latest")
        }

        val proxyUsername = SettingsManager.getSocksUsername()
        val proxyPassword = SettingsManager.getSocksPassword()

        var response = HttpUtil.getUrlContent(
            UrlContentRequest(
                url = url,
                timeout = 5000
            )
        )
        if (response.isNullOrEmpty()) {
            val httpPort = SettingsManager.getHttpPort()
            response = HttpUtil.getUrlContent(
                UrlContentRequest(
                    url = url,
                    timeout = 5000,
                    httpPort = httpPort,
                    proxyUsername = proxyUsername,
                    proxyPassword = proxyPassword
                )
            )
                ?: throw IllegalStateException("Failed to get response")
        }

        val latestRelease = if (includePreRelease) {
            JsonUtil.fromJsonSafe(response, Array<GitHubRelease>::class.java)
                ?.firstOrNull()
                ?: throw IllegalStateException("No pre-release found")
        } else {
            JsonUtil.fromJsonSafe(response, GitHubRelease::class.java)
        }
        if (latestRelease == null) {
            return@withContext CheckUpdateResult(hasUpdate = false)
        }

        val latestVersion = latestRelease.tagName.removePrefix("v")
        LogUtil.i(
            AppConfig.TAG,
            "Found new version: $latestVersion (current: ${BuildConfig.VERSION_NAME})"
        )

        return@withContext if (compareVersions(latestVersion, BuildConfig.VERSION_NAME) > 0) {
            val downloadUrl = getDownloadUrl(latestRelease, Build.SUPPORTED_ABIS[0])
            CheckUpdateResult(
                hasUpdate = true,
                latestVersion = latestVersion,
                releaseNotes = latestRelease.body,
                downloadUrl = downloadUrl,
                isPreRelease = latestRelease.prerelease
            )
        } else {
            CheckUpdateResult(hasUpdate = false)
        }
    }

    internal fun compareVersions(version1: String, version2: String): Int {
        val (base1, suffix1) = splitVersion(version1)
        val (base2, suffix2) = splitVersion(version2)
        val v1 = base1.split(".")
        val v2 = base2.split(".")

        for (i in 0 until maxOf(v1.size, v2.size)) {
            val num1 = if (i < v1.size) v1[i].takeWhile { it.isDigit() }.toIntOrNull() ?: 0 else 0
            val num2 = if (i < v2.size) v2[i].takeWhile { it.isDigit() }.toIntOrNull() ?: 0 else 0
            if (num1 != num2) return num1 - num2
        }
        // Same base version: a build suffix (2.4.7-1) is newer than the bare base (2.4.7).
        return suffix1.compareTo(suffix2)
    }

    private fun splitVersion(version: String): Pair<String, Int> {
        val dash = version.indexOf('-')
        if (dash < 0) return version to 0
        val suffix = version.substring(dash + 1).takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        return version.substring(0, dash) to suffix
    }

    private fun getDownloadUrl(release: GitHubRelease, abi: String): String {
        val fDroid = "fdroid"

        val assetsByAbi = release.assets.filter {
            (it.name.contains(abi, true))
        }

        val asset = if (BuildConfig.APPLICATION_ID.contains(fDroid, ignoreCase = true)) {
            assetsByAbi.firstOrNull { it.name.contains(fDroid) }
        } else {
            assetsByAbi.firstOrNull { !it.name.contains(fDroid) }
        }

        return asset?.browserDownloadUrl
            ?: throw IllegalStateException("No compatible APK found")
    }

    /**
     * Pick the faster reachable route between direct GitHub and the gh-proxy mirror.
     * Works both in mainland China (mirror usually wins) and abroad (direct usually wins).
     */
    suspend fun resolveDownloadUrl(directUrl: String): String {
        val mirrorUrl = AppConfig.APP_DOWNLOAD_MIRROR + directUrl
        val preferMirror = isLikelyMainlandChina()

        val (directMs, mirrorMs) = coroutineScope {
            val direct = async(Dispatchers.IO) { probeLatency(directUrl) }
            val mirror = async(Dispatchers.IO) { probeLatency(mirrorUrl) }
            direct.await() to mirror.await()
        }

        val chosen = when {
            directMs != null && mirrorMs != null -> if (directMs <= mirrorMs) directUrl else mirrorUrl
            directMs != null -> directUrl
            mirrorMs != null -> mirrorUrl
            else -> if (preferMirror) mirrorUrl else directUrl
        }
        LogUtil.i(
            AppConfig.TAG,
            "Update download route: ${if (chosen == directUrl) "direct" else "mirror"} " +
                "(direct=${directMs ?: "fail"}ms, mirror=${mirrorMs ?: "fail"}ms, cn=$preferMirror)"
        )
        return chosen
    }

    private fun probeLatency(url: String): Long? {
        val start = System.currentTimeMillis()
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 2500
                readTimeout = 2500
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "MyProxy-UpdateChecker")
            }
            val code = connection.responseCode
            if (code in 200..399) System.currentTimeMillis() - start else null
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun isLikelyMainlandChina(): Boolean {
        val country = Locale.getDefault().country.uppercase(Locale.US)
        if (country in setOf("CN", "HK", "MO", "TW")) return true
        val tz = TimeZone.getDefault().id
        return tz.startsWith("Asia/Shanghai") ||
            tz.startsWith("Asia/Chongqing") ||
            tz.startsWith("Asia/Harbin") ||
            tz.startsWith("Asia/Urumqi") ||
            tz.startsWith("Asia/Hong_Kong") ||
            tz.startsWith("Asia/Macau") ||
            tz.startsWith("Asia/Taipei")
    }
}
