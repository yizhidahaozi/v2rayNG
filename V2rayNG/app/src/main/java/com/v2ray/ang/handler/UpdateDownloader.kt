package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.BuildConfig
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * In-app APK downloader with byte progress reporting and cooperative cancellation.
 */
object UpdateDownloader {

    data class Progress(
        val downloaded: Long,
        val total: Long,
        val speedBytesPerSec: Long
    )

    @Volatile
    private var currentCall: Call? = null

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    /** Cancels any running download call, unblocking its read. */
    fun cancelCurrent() {
        try {
            currentCall?.cancel()
        } catch (_: Exception) {
        }
        currentCall = null
    }

    suspend fun download(
        url: String,
        targetFile: File,
        onProgress: (Progress) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "MyProxy-Android/${BuildConfig.VERSION_NAME}")
            .header("Accept-Encoding", "identity")
            .build()
        val call = client.newCall(request)
        currentCall = call
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty response body")
                val total = body.contentLength()
                tempFile.parentFile?.mkdirs()
                if (tempFile.exists()) tempFile.delete()

                var downloaded = 0L
                var lastReportTime = 0L
                var lastReportBytes = 0L
                var speed = 0L
                val buffer = ByteArray(256 * 1024)

                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportTime >= 120 || (total > 0 && downloaded >= total)) {
                                if (lastReportTime > 0L) {
                                    val elapsed = (now - lastReportTime).coerceAtLeast(1L)
                                    speed = (downloaded - lastReportBytes) * 1000 / elapsed
                                }
                                lastReportTime = now
                                lastReportBytes = downloaded
                                onProgress(Progress(downloaded, total, speed))
                            }
                        }
                        output.flush()
                    }
                }
                if (total > 0 && downloaded != total) {
                    throw IOException("Incomplete download: $downloaded/$total")
                }
                onProgress(Progress(downloaded, total, speed))

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                targetFile
            }
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            if (e is CancellationException || !coroutineContext.isActive) {
                throw CancellationException("Download cancelled")
            }
            LogUtil.e(AppConfig.TAG, "Update download failed", e)
            throw e
        } finally {
            if (currentCall === call) currentCall = null
        }
    }
}
