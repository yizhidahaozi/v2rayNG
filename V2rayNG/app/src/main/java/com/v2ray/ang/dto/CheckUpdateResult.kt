package com.v2ray.ang.dto

data class CheckUpdateResult(
    val hasUpdate: Boolean,
    val latestVersion: String? = null,
    val releaseNotes: String? = null,
    val downloadUrl: String? = null,
    val error: String? = null,
    val isPreRelease: Boolean = false,
    /** Expected APK size from the release asset metadata (0 when unknown). */
    val apkSize: Long = 0L,
    /** Expected lowercase hex SHA-256 of the release asset (null when the API did not provide one). */
    val apkSha256: String? = null
)