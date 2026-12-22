package com.v2ray.ang.util

/**
 * Heuristics that decide whether an installed app is likely to need the proxy.
 *
 * Chinese apps and preloaded system apps are reachable directly and must stay out of the proxy
 * set, while overseas apps and Google services should be proxied. The built-in rules run before
 * the downloaded package list so a stale or overly broad list can never pull a domestic app in;
 * the installer source is used as a tie-breaker for apps the rules do not know yet.
 */
object ProxyAppClassifier {

    const val GOOGLE_PLAY_INSTALLER = "com.android.vending"

    /** Google webview must never be proxied; its traffic would break system components. */
    private const val GOOGLE_WEBVIEW = "com.google.android.webview"

    /**
     * Package families that are known to be overseas services or clients. Matched before the
     * domestic rules, so international apps under a domestic parent package (for example
     * com.tencent.ig) are still proxied.
     */
    private val OVERSEAS_RULES = listOf(
        // Google
        "com.google",
        "com.android.vending",
        "com.android.chrome",
        "com.chrome",
        // Meta
        "com.facebook",
        "com.instagram.android",
        "com.whatsapp",
        "com.oculus",
        "com.threads",
        // Messaging & social
        "org.telegram",
        "com.telegram",
        "org.thunderdog.challegram",
        "tw.nekomimi.nekogram",
        "com.twitter.android",
        "com.snapchat.android",
        "com.discord",
        "com.reddit.frontpage",
        "com.linkedin.android",
        "com.viber",
        "com.skype",
        "com.linecorp",
        "jp.naver.line",
        "com.kakao.talk",
        "com.bumble",
        "com.grindr",
        "com.tumblr",
        "com.flickr",
        "com.pinterest",
        "com.quora",
        "com.medium.reader",
        "org.thoughtcrime.securesms",
        // Entertainment & media
        "com.netflix",
        "com.spotify",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.kwai",
        "tv.twitch",
        "bbc.mobile",
        "com.cnn",
        "com.nytimes",
        "com.reuters",
        // Tools & productivity
        "com.github.android",
        "com.openai",
        "com.anthropic",
        "com.microsoft",
        "com.slack",
        "notion.id",
        "com.canva",
        "com.figma",
        "com.zoom",
        "us.zoom",
        "com.dropbox",
        "com.box.android",
        "com.evernote",
        "com.trello",
        "com.grammarly",
        "com.duolingo",
        "com.quizlet",
        "com.coursera",
        "com.udemy",
        "org.khanacademy",
        "com.duckduckgo",
        "org.mozilla",
        "com.brave",
        "com.opera",
        "org.wikipedia",
        "com.yahoo",
        // Shopping, travel & finance
        "com.amazon",
        "com.ebay",
        "com.etsy",
        "com.shopify",
        "com.airbnb",
        "com.booking",
        "com.expedia",
        "com.tripadvisor",
        "com.yelp",
        "com.ubercab",
        "com.tinder",
        "com.paypal",
        "com.coinbase",
        "com.binance",
        "com.kraken",
        "com.blockchain",
        "ch.protonmail",
        "me.proton",
        "com.lastpass",
        "com.onepassword",
        "com.bitwarden",
        // Games & creative tools
        "com.valvesoftware",
        "com.supercell",
        "com.roblox",
        "com.epicgames",
        "com.ea",
        "com.activision",
        "com.nianticlabs",
        "com.miHoYo.Global",
        "com.HoYoverse",
        "com.picsart",
        "com.adobe",
        // International apps published under domestic companies
        "com.tencent.ig",
        "com.pubg",
        "com.mojang"
    )

    /**
     * Package families of domestic apps, Chinese OEMs and AOSP system components. These connect
     * directly and must never be proxied even if a downloaded list mentions them.
     */
    private val DOMESTIC_RULES = listOf(
        // Tencent, Alibaba, ByteDance, Baidu, NetEase and other Chinese platforms
        "com.tencent",
        "com.qq",
        "com.taobao",
        "com.tmall",
        "com.alibaba",
        "com.aliyun",
        "com.alipay",
        "com.eg.android.alipaygphone",
        "com.antfortune",
        "com.jingdong",
        "com.jd",
        "com.xunmeng",
        "com.pinduoduo",
        "com.achievo.vipshop",
        "com.suning",
        "com.sina",
        "com.weibo",
        "com.immomo",
        "com.baidu",
        "com.ss.android",
        "com.bytedance",
        "com.xingin",
        "com.bilibili",
        "tv.danmaku",
        "com.zhihu",
        "com.douban",
        "com.netease",
        "com.qiyi",
        "com.iqiyi",
        "com.youku",
        "com.tudou",
        "com.hunantv",
        "com.mgtv",
        "com.kugou",
        "com.ximalaya",
        "com.dragon.read",
        "com.qidian",
        "com.smzdm",
        "com.kuaishou",
        "com.smile.gifmaker",
        // Local life, travel & maps
        "com.dianping",
        "com.sankuai",
        "com.meituan",
        "com.ctrip",
        "com.qunar",
        "com.tongcheng",
        "com.autonavi",
        "com.sdu.didi",
        "com.caocaokeji",
        // Chinese banks & payment
        "com.icbc",
        "com.chinamworld",
        "com.ccb",
        "com.bankcomm",
        "cmb.pb",
        "com.cmbchina",
        "com.spdb",
        "com.psbc",
        "com.abchina",
        "com.unionpay",
        "com.cgbchina",
        "com.ecitic",
        "com.citic",
        "com.cebbank",
        "com.chinapay",
        // Carriers, portals, security & office
        "com.qihoo",
        "com.sohu",
        "com.ifeng",
        "com.cctv",
        "com.chinaunicom",
        "com.chinamobile",
        "com.chinatelecom",
        "com.sogou",
        "com.so.com",
        "com.kingsoft",
        "cn.wps",
        "com.wps",
        "com.youdao",
        "com.xueqiu",
        "com.hexin",
        "com.eastmoney",
        // Chinese OEMs and AOSP/system components
        "com.miui",
        "com.xiaomi",
        "com.huawei",
        "com.hihonor",
        "com.honor",
        "com.oppo",
        "com.coloros",
        "com.heytap",
        "com.vivo",
        "com.bbk",
        "com.iqoo",
        "com.meizu",
        "com.nubia",
        "com.zte",
        "com.oneplus",
        "com.realme",
        "com.android",
        "android",
        // Domestic game studios
        "com.mihoyo",
        "com.hypergryph",
        "com.papegames"
    )

    /** Installers of Chinese app stores and vendor stores. Apps from them are domestic. */
    private val DOMESTIC_STORE_INSTALLERS = setOf(
        "com.xiaomi.market",
        "com.xiaomi.gamecenter",
        "com.huawei.appmarket",
        "com.huawei.gamebox",
        "com.hihonor.appmarket",
        "com.heytap.market",
        "com.oppo.market",
        "com.bbk.appstore",
        "com.vivo.appstore",
        "com.tencent.android.qqdownloader",
        "com.qihoo.appstore",
        "com.baidu.appsearch",
        "com.lenovo.leos.appstore",
        "com.meizu.mstore",
        "com.coolapk.market",
        "com.wandoujia.phoenix2",
        "com.taobao.appcenter",
        "com.ali.mobilemarket"
    )

    private fun normalize(packageName: String): String = packageName.trim().lowercase()

    private fun matches(packageName: String, rule: String): Boolean =
        packageName == rule || packageName.startsWith("$rule.")

    /** True when the package belongs to a known overseas service or client. */
    fun isOverseas(packageName: String): Boolean {
        val pkg = normalize(packageName)
        if (pkg == GOOGLE_WEBVIEW || pkg.startsWith("$GOOGLE_WEBVIEW.")) return false
        return OVERSEAS_RULES.any { matches(pkg, it.lowercase()) }
    }

    /** True when the package belongs to a domestic app family, OEM or AOSP component. */
    fun isDomestic(packageName: String): Boolean {
        val pkg = normalize(packageName)
        return DOMESTIC_RULES.any { matches(pkg, it.lowercase()) }
    }

    /** True when the app was installed from a Chinese vendor or third-party app store. */
    fun isFromDomesticStore(installerPackage: String?): Boolean =
        installerPackage != null && normalize(installerPackage) in DOMESTIC_STORE_INSTALLERS

    /** True when the app was installed through Google Play. */
    fun isFromGooglePlay(installerPackage: String?): Boolean =
        installerPackage != null && normalize(installerPackage) == GOOGLE_PLAY_INSTALLER

    /**
     * Decides whether an installed app should use the proxy.
     *
     * @param packageName installed package name
     * @param isSystemApp whether the package is a preloaded system app
     * @param installerPackage installer that delivered the app, if known
     * @param proxyPackages package names from the downloaded/asset proxy list
     */
    fun shouldProxy(
        packageName: String,
        isSystemApp: Boolean,
        installerPackage: String?,
        proxyPackages: Set<String>
    ): Boolean {
        val pkg = normalize(packageName)
        val installer = installerPackage?.let { normalize(it) }

        // System webview must stay direct; proxying it breaks in-app browsers.
        if (pkg == GOOGLE_WEBVIEW || pkg.startsWith("$GOOGLE_WEBVIEW.")) return false
        // Known international apps always win, even when they share a domestic parent package.
        if (isOverseas(pkg)) return true
        // Domestic apps and system components never need the proxy.
        if (isDomestic(pkg)) return false
        // Explicit entries in the proxy list are trusted.
        if (pkg in proxyPackages) return true
        // Chinese store installs are domestic by default.
        if (installer != null && isFromDomesticStore(installer)) return false
        // Third-party apps delivered by Google Play are usually overseas services.
        if (installer != null && isFromGooglePlay(installer)) return true
        // Preloaded apps that no rule matched are safer left direct.
        if (isSystemApp) return false
        return false
    }
}
