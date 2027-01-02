package com.v2ray.ang.util

import java.io.File
import java.security.MessageDigest
import java.util.Locale

/** Digest helpers used to verify update packages against GitHub release asset metadata. */
object FileDigestUtil {

    /** Lowercase hex SHA-256 of [file]. */
    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Normalizes a GitHub asset digest such as "sha256:AB12..." into 64 lowercase hex chars.
     * Returns null when the value is missing or not a SHA-256 digest.
     */
    fun normalizeSha256(digest: String?): String? {
        val value = digest?.trim()?.lowercase(Locale.US) ?: return null
        val hex = value.removePrefix("sha256:")
        return hex.takeIf { candidate ->
            candidate.length == 64 && candidate.all { it in '0'..'9' || it in 'a'..'f' }
        }
    }
}
