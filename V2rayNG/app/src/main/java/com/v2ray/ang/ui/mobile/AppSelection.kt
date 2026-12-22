package com.v2ray.ang.ui.mobile

import com.v2ray.ang.dto.AppInfo
import com.v2ray.ang.util.ProxyAppClassifier

/**
 * Pure selection operations shared by application-list screens.
 *
 * Keeping the calculations separate lets bulk actions build one result before it is published.
 */
internal object AppSelection {

    fun invert(currentSelection: Set<String>, packageNames: Collection<String>): Set<String> {
        return currentSelection.toMutableSet().apply {
            packageNames.forEach { packageName ->
                if (!add(packageName)) {
                    remove(packageName)
                }
            }
        }
    }

    /**
     * Parses a proxy package list (one package name per line) into a normalized lookup set.
     * Blank lines and comments are ignored, and names are compared case-insensitively.
     */
    fun parseProxyList(proxyAppList: String): Set<String> {
        return proxyAppList.lineSequence()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toSet()
    }

    /**
     * Builds the selected package set for an imported list: a package is proxied only when the
     * list names it explicitly (exact match, no substring matching).
     */
    fun fromProxyList(
        packageNames: Collection<String>,
        proxyAppList: String,
        bypassApps: Boolean,
        forceGoogleApps: Boolean
    ): Set<String> {
        val proxyPackages = parseProxyList(proxyAppList)
        return buildSet(packageNames.size) {
            packageNames.forEach { packageName ->
                val normalized = packageName.lowercase()
                val shouldProxy = when {
                    forceGoogleApps && normalized == "com.google.android.webview" -> false
                    forceGoogleApps && (normalized == "com.google" || normalized.startsWith("com.google.")) -> true
                    else -> normalized in proxyPackages
                }
                val shouldSelect = if (bypassApps) !shouldProxy else shouldProxy
                if (shouldSelect) {
                    add(packageName)
                }
            }
        }
    }

    /**
     * Smart automatic selection for the per-app proxy screen.
     *
     * Overseas apps, Google services and Google Play installs are proxied; domestic apps,
     * Chinese store installs and unmatched preloaded system apps stay direct. Only packages
     * that can use the network are considered when a list of installed apps is supplied.
     */
    fun smartProxySelection(
        apps: Collection<AppInfo>,
        proxyAppList: String,
        bypassApps: Boolean,
        selfPackage: String,
        installerOf: (String) -> String? = { null }
    ): Set<String> {
        val proxyPackages = parseProxyList(proxyAppList)
        val self = selfPackage.lowercase()
        return buildSet(apps.size) {
            apps.forEach { app ->
                val packageName = app.packageName
                val shouldProxy = packageName.lowercase() != self &&
                        ProxyAppClassifier.shouldProxy(
                            packageName = packageName,
                            isSystemApp = app.isSystemApp,
                            installerPackage = installerOf(packageName),
                            proxyPackages = proxyPackages
                        )
                val shouldSelect = if (bypassApps) !shouldProxy else shouldProxy
                if (shouldSelect) {
                    add(packageName)
                }
            }
        }
    }
}
