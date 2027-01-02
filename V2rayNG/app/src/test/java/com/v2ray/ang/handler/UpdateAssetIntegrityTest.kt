package com.v2ray.ang.handler

import com.v2ray.ang.dto.GitHubRelease
import com.v2ray.ang.util.FileDigestUtil
import com.v2ray.ang.util.JsonUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.File

class UpdateAssetIntegrityTest {

    @Test
    fun parsesAssetSizeAndDigestAndSelectsByFlavor() {
        val digest = "ab".repeat(32)
        val json = """
            [
              {
                "tag_name": "v2.4.10-3",
                "body": "notes",
                "prerelease": false,
                "assets": [
                  {
                    "name": "MyProxy_2.4.10-3-fdroid_arm64-v8a.apk",
                    "browser_download_url": "https://example.com/arm64-fdroid.apk",
                    "size": 23456
                  },
                  {
                    "name": "MyProxy_2.4.10-3_arm64-v8a.apk",
                    "browser_download_url": "https://example.com/arm64.apk",
                    "size": 12345,
                    "digest": "sha256:$digest"
                  }
                ]
              }
            ]
        """.trimIndent()
        val release = JsonUtil.fromJsonSafe(json, Array<GitHubRelease>::class.java)!!.first()

        val play = UpdateCheckerManager.selectDownloadAsset(release, "arm64-v8a", isFdroidBuild = false)
        assertEquals("https://example.com/arm64.apk", play.browserDownloadUrl)
        assertEquals(12345L, play.size)
        assertEquals(digest, FileDigestUtil.normalizeSha256(play.digest))

        val fdroid = UpdateCheckerManager.selectDownloadAsset(release, "arm64-v8a", isFdroidBuild = true)
        assertEquals(23456L, fdroid.size)
        assertNull(FileDigestUtil.normalizeSha256(fdroid.digest))
    }

    @Test
    fun digestNormalizationRejectsNonSha256Values() {
        assertNull(FileDigestUtil.normalizeSha256(null))
        assertNull(FileDigestUtil.normalizeSha256(""))
        assertNull(FileDigestUtil.normalizeSha256("md5:" + "a".repeat(32)))
        assertNull(FileDigestUtil.normalizeSha256("sha256:xyz"))
        assertEquals("a".repeat(64), FileDigestUtil.normalizeSha256("SHA256:" + "A".repeat(64)))
    }

    @Test
    fun sha256HexMatchesKnownDigest() {
        val file = File.createTempFile("apk-digest", ".bin")
        try {
            file.writeBytes("abc".toByteArray())
            assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                FileDigestUtil.sha256Hex(file)
            )
        } finally {
            file.delete()
        }
    }
}
