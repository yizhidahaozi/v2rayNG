package com.v2ray.ang.vm

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.viewModelScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.dto.CheckUpdateResult
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.UpdateCheckerManager
import com.v2ray.ang.handler.UpdateDownloader
import com.v2ray.ang.util.FileDigestUtil
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data object Resolving : UpdateDownloadState()
    data class Downloading(
        val progress: Float,
        val downloaded: Long,
        val total: Long,
        val speedBytesPerSec: Long
    ) : UpdateDownloadState()

    data class Ready(val file: File) : UpdateDownloadState()
    /** [apkInvalid] marks a downloaded file that failed APK verification; the UI makes it tappable to retry. */
    data class Failed(val message: String?, val apkInvalid: Boolean = false) : UpdateDownloadState()
}

class CheckUpdateViewModel(application: Application) : BaseViewModel(application) {

    private val _checkPreRelease = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_CHECK_UPDATE_PRE_RELEASE, false)
    )
    val checkPreRelease: StateFlow<Boolean> = _checkPreRelease.asStateFlow()

    private val _updateResult = MutableStateFlow<CheckUpdateResult?>(null)
    val updateResult: StateFlow<CheckUpdateResult?> = _updateResult.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    private var downloadJob: Job? = null

    init {
        cleanupStaleDownloads()
    }

    private fun cleanupStaleDownloads() {
        try {
            val dir = File(getApplication<Application>().cacheDir, "updates")
            if (!dir.isDirectory) return
            dir.listFiles()?.forEach { f ->
                if (f.isFile) f.delete()
            }
        } catch (_: Exception) {
        }
    }

    val versionText: String by lazy {
        val libVersion = CoreNativeManager.getLibVersion()
        "v${BuildConfig.VERSION_NAME} ($libVersion)"
    }

    fun toggleCheckPreRelease(enabled: Boolean) {
        _checkPreRelease.value = enabled
        MmkvManager.encodeSettings(AppConfig.PREF_CHECK_UPDATE_PRE_RELEASE, enabled)
    }

    fun checkForUpdates() {
        launchLoading {
            try {
                val result = UpdateCheckerManager.checkForUpdate(_checkPreRelease.value)
                if (result.hasUpdate) {
                    _updateResult.value = result
                    _downloadState.value = UpdateDownloadState.Idle
                    _showUpdateDialog.value = true
                } else {
                    toastSuccess(R.string.update_already_latest_version)
                }
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to check for updates", e)
                toastError(R.string.toast_failure)
            }
        }
    }

    /** Silent check used on app launch; never toasts, only shows the dialog when an update exists. */
    fun autoCheckForUpdates() {
        viewModelScope.launch {
            try {
                val result = UpdateCheckerManager.checkForUpdate(false)
                if (result.hasUpdate) {
                    _updateResult.value = result
                    _downloadState.value = UpdateDownloadState.Idle
                    _showUpdateDialog.value = true
                }
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Auto update check failed", e)
            }
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    /** Starts an in-app APK download with progress; opens the installer when finished. */
    fun startDownload(context: Context, directUrl: String) {
        val appContext = context.applicationContext
        downloadJob?.cancel()
        UpdateDownloader.cancelCurrent()
        _downloadState.value = UpdateDownloadState.Resolving
        downloadJob = viewModelScope.launch {
            try {
                val preferred = try {
                    UpdateCheckerManager.resolveDownloadUrl(directUrl)
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Failed to resolve download route", e)
                    directUrl
                }
                // Fastest probed route first, then every other route as automatic fallback.
                val routes = (listOf(preferred) + UpdateCheckerManager.buildCandidateUrls(directUrl)).distinct()

                val update = _updateResult.value
                val version = update?.latestVersion ?: "latest"
                val dir = File(appContext.cacheDir, "updates").apply { mkdirs() }
                val target = File(dir, "MyProxy_${version}.apk")
                // Remove leftovers from previous updates.
                dir.listFiles()?.forEach { f ->
                    if (f.isFile && f.absolutePath != target.absolutePath) f.delete()
                }

                var lastError: Exception? = null
                var lastInvalidApk = false
                for ((index, url) in routes.withIndex()) {
                    _downloadState.value = UpdateDownloadState.Downloading(0f, 0L, -1L, 0L)
                    val label = UpdateCheckerManager.routeLabel(url, directUrl)
                    LogUtil.i(AppConfig.TAG, "Download update via $label: $url")
                    var slowSince = 0L
                    var slowSwitch = false
                    val canFallback = index < routes.lastIndex
                    val file = try {
                        UpdateDownloader.download(url, target) { progress ->
                            val fraction = if (progress.total > 0) {
                                (progress.downloaded.toFloat() / progress.total).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            _downloadState.value = UpdateDownloadState.Downloading(
                                fraction,
                                progress.downloaded,
                                progress.total,
                                progress.speedBytesPerSec
                            )
                            if (canFallback && progress.total > 512 * 1024) {
                                val now = System.currentTimeMillis()
                                if (progress.speedBytesPerSec in 1 until SLOW_ROUTE_BPS) {
                                    if (slowSince == 0L) slowSince = now
                                    if (now - slowSince >= SLOW_ROUTE_MS) {
                                        slowSwitch = true
                                        LogUtil.w(
                                            AppConfig.TAG,
                                            "Route $label too slow (${progress.speedBytesPerSec / 1024}KB/s), switching"
                                        )
                                        UpdateDownloader.cancelCurrent()
                                    }
                                } else {
                                    slowSince = 0L
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        lastInvalidApk = false
                        LogUtil.w(
                            AppConfig.TAG,
                            "Update download failed on $label" +
                                (if (slowSwitch) " (too slow)" else "") +
                                ", fallback=$canFallback"
                        )
                        if (canFallback) continue else break
                    }

                    // A mirror can answer 200 with an HTML error page or a truncated body, so verify the
                    // bytes against the release asset metadata (size + SHA-256) before trusting them.
                    val integrityError = verifyDownloadedApk(file, update)
                    if (integrityError != null) {
                        LogUtil.w(
                            AppConfig.TAG,
                            "Update package from $label rejected ($integrityError), fallback=$canFallback"
                        )
                        file.delete()
                        lastError = IOException(integrityError)
                        lastInvalidApk = true
                        if (canFallback) continue else break
                    }
                    if (!validateApk(appContext, file)) {
                        LogUtil.w(
                            AppConfig.TAG,
                            "Update package from $label failed APK validation, fallback=$canFallback"
                        )
                        file.delete()
                        lastError = null
                        lastInvalidApk = true
                        if (canFallback) continue else break
                    }
                    _downloadState.value = UpdateDownloadState.Ready(file)
                    return@launch
                }

                if (lastInvalidApk) {
                    _downloadState.value = UpdateDownloadState.Failed(
                        getApplication<Application>().getString(R.string.update_apk_invalid),
                        apkInvalid = true
                    )
                } else {
                    val reason = lastError?.message?.takeIf { it.isNotBlank() }
                    _downloadState.value = UpdateDownloadState.Failed(
                        if (reason != null) {
                            getApplication<Application>().getString(R.string.update_download_failed_reason, reason)
                        } else {
                            getApplication<Application>().getString(R.string.update_download_failed_generic)
                        }
                    )
                }
            } catch (e: CancellationException) {
                _downloadState.value = UpdateDownloadState.Idle
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to download update", e)
                val reason = e.message?.takeIf { it.isNotBlank() }
                _downloadState.value = UpdateDownloadState.Failed(
                    if (reason != null) {
                        getApplication<Application>().getString(R.string.update_download_failed_reason, reason)
                    } else {
                        getApplication<Application>().getString(R.string.update_download_failed_generic)
                    }
                )
            }
        }
    }

    fun cancelDownload() {
        UpdateDownloader.cancelCurrent()
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = UpdateDownloadState.Idle
    }

    /** Clears temporary download state without touching the dialog. */
    fun resetDownload() {
        UpdateDownloader.cancelCurrent()
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = UpdateDownloadState.Idle
    }

    fun retryDownload(context: Context) {
        val url = _updateResult.value?.downloadUrl ?: return
        startDownload(context, url)
    }

    /** Opens the system installer for the downloaded APK, requesting unknown-sources permission first. */
    fun installDownloaded(context: Context) {
        val state = _downloadState.value as? UpdateDownloadState.Ready ?: return
        val file = state.file
        if (!file.exists()) {
            resetDownload()
            toastError(R.string.toast_failure)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            try {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to open install permission settings", e)
                toastError(R.string.toast_failure)
            }
            return
        }
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.cache", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to launch installer", e)
            toastError(R.string.toast_failure)
        }
    }

    /** Browser fallback used only when the in-app download keeps failing. */
    fun openInBrowser(context: Context) {
        _updateResult.value?.downloadUrl?.let { Utils.openUri(context, it) }
    }

    private fun validateApk(context: Context, file: File): Boolean {
        return try {
            val pm = context.packageManager
            val packageName = context.packageName
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val archive = pm.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.GET_SIGNING_CERTIFICATES
                ) ?: return false
                if (archive.packageName != packageName) return false
                val archiveVersion = archive.versionName
                if (archiveVersion.isNullOrBlank() ||
                    UpdateCheckerManager.compareVersions(archiveVersion, BuildConfig.VERSION_NAME) <= 0
                ) return false
                val archiveSigs = archive.signingInfo?.apkContentsSigners ?: return false
                val currentSigs = pm.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                ).signingInfo?.apkContentsSigners ?: return false
                fingerprints(archiveSigs) == fingerprints(currentSigs)
            } else {
                @Suppress("DEPRECATION")
                val archive = pm.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.GET_SIGNATURES
                ) ?: return false
                if (archive.packageName != packageName) return false
                val archiveVersion = archive.versionName
                if (archiveVersion.isNullOrBlank() ||
                    UpdateCheckerManager.compareVersions(archiveVersion, BuildConfig.VERSION_NAME) <= 0
                ) return false
                @Suppress("DEPRECATION")
                val archiveSigs = archive.signatures ?: return false
                @Suppress("DEPRECATION")
                val currentSigs = pm.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNATURES
                ).signatures ?: return false
                fingerprints(archiveSigs) == fingerprints(currentSigs)
            }
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to validate update APK", e)
            false
        }
    }

    /**
     * Compares the downloaded file against the release asset metadata (size and SHA-256 from the
     * GitHub API). Returns a short mismatch description, or null when the file matches or when the
     * metadata is unavailable (older cached API responses).
     */
    private suspend fun verifyDownloadedApk(file: File, update: CheckUpdateResult?): String? =
        withContext(Dispatchers.IO) {
            val expectedSize = update?.apkSize ?: 0L
            if (expectedSize > 0 && file.length() != expectedSize) {
                return@withContext "size ${file.length()} != $expectedSize"
            }
            val expectedSha256 = update?.apkSha256?.lowercase(Locale.US)
            if (!expectedSha256.isNullOrEmpty()) {
                val actual = FileDigestUtil.sha256Hex(file)
                if (actual != expectedSha256) {
                    return@withContext "sha256 $actual != $expectedSha256"
                }
            }
            null
        }

    private fun fingerprints(signatures: Array<Signature>): Set<String> {
        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.map { sig ->
            digest.reset()
            digest.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }
    companion object {
        private const val SLOW_ROUTE_BPS = 25 * 1024L
        private const val SLOW_ROUTE_MS = 6000L
    }

}
