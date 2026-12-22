package com.v2ray.ang.util

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProxyAppClassifierTest {

    @Test
    fun domesticAppsAreNeverProxied() {
        assertTrue(ProxyAppClassifier.isDomestic("com.tencent.mm"))
        assertTrue(ProxyAppClassifier.isDomestic("com.eg.android.AlipayGphone"))
        assertTrue(ProxyAppClassifier.isDomestic("com.taobao.taobao"))
        assertTrue(ProxyAppClassifier.isDomestic("com.ss.android.ugc.aweme"))

        assertFalse(
            ProxyAppClassifier.shouldProxy(
                packageName = "com.tencent.mm",
                isSystemApp = false,
                installerPackage = "com.android.vending",
                proxyPackages = setOf("com.tencent.mm")
            )
        )
    }

    @Test
    fun overseasAppsAreProxiedEvenFromDomesticParentPackage() {
        assertTrue(ProxyAppClassifier.isOverseas("org.telegram.messenger"))
        assertTrue(ProxyAppClassifier.isOverseas("com.facebook.katana"))
        assertTrue(ProxyAppClassifier.isOverseas("com.tencent.ig"))
        assertTrue(ProxyAppClassifier.isOverseas("com.google.android.gms"))

        assertTrue(
            ProxyAppClassifier.shouldProxy(
                packageName = "org.telegram.messenger",
                isSystemApp = false,
                installerPackage = "com.tencent.android.qqdownloader",
                proxyPackages = emptySet()
            )
        )
    }

    @Test
    fun googleWebviewStaysDirect() {
        assertFalse(ProxyAppClassifier.isOverseas("com.google.android.webview"))
        assertFalse(
            ProxyAppClassifier.shouldProxy(
                packageName = "com.google.android.webview",
                isSystemApp = true,
                installerPackage = "com.android.vending",
                proxyPackages = setOf("com.google.android.webview")
            )
        )
    }

    @Test
    fun googlePlayInstallsAreProxiedAndChineseStoreInstallsAreNot() {
        assertTrue(
            ProxyAppClassifier.shouldProxy(
                packageName = "com.example.unknown",
                isSystemApp = false,
                installerPackage = "com.android.vending",
                proxyPackages = emptySet()
            )
        )
        assertFalse(
            ProxyAppClassifier.shouldProxy(
                packageName = "com.example.unknown",
                isSystemApp = false,
                installerPackage = "com.xiaomi.market",
                proxyPackages = emptySet()
            )
        )
    }

    @Test
    fun explicitListEntriesAreHonouredForUnknownApps() {
        assertTrue(
            ProxyAppClassifier.shouldProxy(
                packageName = "com.example.unknown",
                isSystemApp = false,
                installerPackage = null,
                proxyPackages = setOf("com.example.unknown")
            )
        )
        assertFalse(
            ProxyAppClassifier.shouldProxy(
                packageName = "com.example.unknown",
                isSystemApp = true,
                installerPackage = null,
                proxyPackages = emptySet()
            )
        )
    }

    @Test
    fun shortListEntryDoesNotMatchLongerPackages() {
        // "android" appears in the downloaded list but must not pull every com.android.* app in.
        assertFalse(
            ProxyAppClassifier.shouldProxy(
                packageName = "com.android.settings",
                isSystemApp = true,
                installerPackage = null,
                proxyPackages = setOf("android")
            )
        )
    }
}
