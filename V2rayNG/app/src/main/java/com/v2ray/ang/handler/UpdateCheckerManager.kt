package com.v2ray.ang.handler

import android.os.Build
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.dto.GitHubRelease
import com.v2ray.ang.dto.UrlContentRequest
import com.v2ray.ang.extension.concatUrl
import com.v2ray.ang.util.FileDigestUtil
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

        val httpPort = SettingsManager.getHttpPort()
        var response: String? = null
        for (request in buildUpdateCheckRequests(url, httpPort, proxyUsername, proxyPassword)) {
            response = HttpUtil.getUrlContent(request)
            if (!response.isNullOrEmpty()) break
        }
        if (response.isNullOrEmpty()) {
            throw IllegalStateException("Failed to get response")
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
            val asset = selectDownloadAsset(
                latestRelease,
                Build.SUPPORTED_ABIS[0],
                BuildConfig.APPLICATION_ID.contains("fdroid", ignoreCase = true)
            )
            CheckUpdateResult(
                hasUpdate = true,
                latestVersion = latestVersion,
                releaseNotes = latestRelease.body,
                downloadUrl = asset.browserDownloadUrl,
                isPreRelease = latestRelease.prerelease,
                apkSize = asset.size,
                apkSha256 = FileDigestUtil.normalizeSha256(asset.digest)
            )
        } else {
            CheckUpdateResult(hasUpdate = false)
        }
    }

    /**
     * Builds fallback routes for the update check: direct GitHub API, the configured
     * mirror (which also avoids unauthenticated api.github.com rate limits), then the
     * same two routes through the user's HTTP proxy.
     */
    internal fun buildUpdateCheckRequests(
        apiUrl: String,
        httpPort: Int,
        proxyUsername: String?,
        proxyPassword: String?,
    ): List<UrlContentRequest> {
        val mirrorUrl = AppConfig.APP_DOWNLOAD_MIRROR + apiUrl
        return listOf(
            UrlContentRequest(url = apiUrl, timeout = 5000),
            UrlContentRequest(url = mirrorUrl, timeout = 5000),
            UrlContentRequest(
                url = apiUrl,
                timeout = 5000,
                httpPort = httpPort,
                proxyUsername = proxyUsername,
                proxyPassword = proxyPassword
            ),
            UrlContentRequest(
                url = mirrorUrl,
                timeout = 5000,
                httpPort = httpPort,
                proxyUsername = proxyUsername,
                proxyPassword = proxyPassword
            )
        )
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

    /**
     * Picks the release asset matching the device ABI and this build's distribution flavor.
     * The chosen asset also carries the size and SHA-256 digest used to verify the download.
     */
    internal fun selectDownloadAsset(
        release: GitHubRelease,
        abi: String,
        isFdroidBuild: Boolean
    ): GitHubRelease.Asset {
        val assetsByAbi = release.assets.filter {
            it.name.contains(abi, true)
        }

        val asset = if (isFdroidBuild) {
            assetsByAbi.firstOrNull { it.name.contains("fdroid") }
        } else {
            assetsByAbi.firstOrNull { !it.name.contains("fdroid") }
        }

        return asset ?: throw IllegalStateException("No compatible APK found")
    }

    /**
     * Pick the fastest reachable route among direct GitHub and the configured mirrors.
     * Probes a small ranged chunk of the real asset and compares throughput, so a mirror with
     * low latency but slow bandwidth does not get picked over a faster one.
     */
    suspend fun resolveDownloadUrl(directUrl: String): String {
        val candidates = buildCandidateUrls(directUrl)
        val preferMirror = isLikelyMainlandChina()

        val speeds = coroutineScope {
            candidates.map { url ->
                async(Dispatchers.IO) { url to probeSpeed(url) }
            }.map { it.await() }
        }
        val chosen = speeds
            .filter { it.second != null }
            .maxByOrNull { it.second ?: 0L }
            ?.first
            ?: if (preferMirror) AppConfig.APP_DOWNLOAD_MIRROR + directUrl else directUrl

        LogUtil.i(
            AppConfig.TAG,
            "Update download route: ${routeLabel(chosen, directUrl)} (" +
                speeds.joinToString(", ") { "${routeLabel(it.first, directUrl)}=${it.second?.let { bps -> "${bps / 1024}KB/s" } ?: "fail"}" } +
                ", cn=$preferMirror)"
        )
        return chosen
    }

    fun buildCandidateUrls(directUrl: String): List<String> {
        val mirrors = AppConfig.APP_DOWNLOAD_MIRRORS.map { it + directUrl }
        return (listOf(directUrl) + mirrors + AppConfig.APP_DOWNLOAD_MIRROR + directUrl).distinct()
    }

    fun routeLabel(url: String, directUrl: String): String {
        if (url == directUrl) return "direct"
        val matched = AppConfig.APP_DOWNLOAD_MIRRORS.firstOrNull { url == it + directUrl }
        return if (matched != null) matched.substringAfter("://").substringBefore('/') else "mirror"
    }

    private fun probeSpeed(url: String): Long? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2500
                readTimeout = 3000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "MyProxy-UpdateChecker")
                setRequestProperty("Range", "bytes=0-${PROBE_BYTES - 1}")
                setRequestProperty("Accept-Encoding", "identity")
            }
            val code = connection.responseCode
            if (code !in 200..299) return null
            val start = System.nanoTime()
            var total = 0L
            var elapsedMs = 0L
            connection.inputStream.use { stream ->
                val buffer = ByteArray(64 * 1024)
                while (total < PROBE_BYTES) {
                    val want = minOf(buffer.size.toLong(), PROBE_BYTES - total).toInt()
                    val read = stream.read(buffer, 0, want)
                    if (read == -1) break
                    total += read
                    elapsedMs = (System.nanoTime() - start) / 1_000_000
                    if (elapsedMs >= PROBE_WINDOW_MS) break
                }
            }
            if (total < MIN_PROBE_BYTES) return null
            total * 1000 / elapsedMs.coerceAtLeast(1L)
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
    private const val PROBE_BYTES = 384 * 1024L
    private const val MIN_PROBE_BYTES = 8 * 1024L
    private const val PROBE_WINDOW_MS = 1800L

}
