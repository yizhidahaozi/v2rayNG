package com.v2ray.ang.ui.mobile

import com.v2ray.ang.dto.AppInfo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AppSelectionTest {

    private fun app(packageName: String, system: Boolean = false) =
        AppInfo(packageName, packageName, system, 0)

    @Test
    fun fromProxyListMatchesExactPackageNamesOnly() {
        val installed = listOf("com.android.chrome", "com.example.other", "android")
        val selected = AppSelection.fromProxyList(
            packageNames = installed,
            proxyAppList = "android\ncom.play.pkg\n",
            bypassApps = false,
            forceGoogleApps = false
        )
        // "android" must not drag in com.android.chrome; forceGoogleApps is off for imports.
        assertEquals(setOf("android"), selected)
    }

    @Test
    fun smartSelectionSkipsDomesticAppsAndPicksOverseas() {
        val apps = listOf(
            app("com.tencent.mm"),
            app("com.taobao.taobao"),
            app("org.telegram.messenger"),
            app("com.google.android.youtube"),
            app("com.example.chinese"),
            app("com.v2ray.ang"),
            app("com.android.settings", system = true)
        )
        val selected = AppSelection.smartProxySelection(
            apps = apps,
            proxyAppList = "android\ncom.tencent.mm",
            bypassApps = false,
            selfPackage = "com.v2ray.ang",
            installerOf = { pkg ->
                when (pkg) {
                    "com.example.chinese" -> "com.xiaomi.market"
                    "com.v2ray.ang" -> "com.android.vending"
                    else -> null
                }
            }
        )
        assertEquals(setOf("org.telegram.messenger", "com.google.android.youtube"), selected)
    }

    @Test
    fun smartSelectionUsesInstallerSourceAsTieBreaker() {
        val apps = listOf(
            app("com.example.fromplay"),
            app("com.example.fromhuawei")
        )
        val selected = AppSelection.smartProxySelection(
            apps = apps,
            proxyAppList = "",
            bypassApps = false,
            selfPackage = "com.v2ray.ang",
            installerOf = { pkg ->
                when (pkg) {
                    "com.example.fromplay" -> "com.android.vending"
                    "com.example.fromhuawei" -> "com.huawei.appmarket"
                    else -> null
                }
            }
        )
        assertEquals(setOf("com.example.fromplay"), selected)
    }

    @Test
    fun smartSelectionInvertsForBypassMode() {
        val apps = listOf(
            app("com.tencent.mm"),
            app("com.google.android.youtube")
        )
        val selected = AppSelection.smartProxySelection(
            apps = apps,
            proxyAppList = "",
            bypassApps = true,
            selfPackage = "com.v2ray.ang"
        )
        assertEquals(setOf("com.tencent.mm"), selected)
    }
}
