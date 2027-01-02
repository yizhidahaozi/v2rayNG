package com.v2ray.ang.handler

import android.text.TextUtils
import android.util.Log
import com.tencent.mmkv.MMKV
import com.v2ray.ang.AngApplication
import com.v2ray.ang.AppConfig
import com.v2ray.ang.AppConfig.DEFAULT_SUBSCRIPTION_ID
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.util.JsonUtil
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.MockMakers
import org.mockito.Mockito
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SubscriptionIndexTest {
    private val mainValues = mutableMapOf<String, String>()
    private val subValues = mutableMapOf<String, String>()
    private val profileValues = mutableMapOf<String, String>()
    private val settingsValues = mutableMapOf<String, String>()

    @BeforeEach
    fun prepareStorage() {
        settingsValues.clear()
        for ((storage, values) in listOf(
            main to mainValues,
            subs to subValues,
            profiles to profileValues,
            settings to settingsValues
        )) {
            reset(storage)
            whenever(storage.decodeString(any())).thenAnswer { values[it.getArgument<String>(0)] }
            whenever(storage.encode(any<String>(), any<String>())).thenAnswer {
                values[it.getArgument(0)] = it.getArgument(1)
                true
            }
            whenever(storage.decodeBool(any<String>(), anyBoolean())).thenAnswer {
                values[it.getArgument<String>(0)] == "true"
            }
            whenever(storage.encode(any<String>(), any<Boolean>())).thenAnswer {
                values[it.getArgument(0)] = it.getArgument<Boolean>(1).toString()
                true
            }
            whenever(storage.allKeys()).thenAnswer { values.keys.toTypedArray() }
        }
    }

    @Test
    fun duplicateIdsKeepTheirFirstPositionWithoutWritingStorage() {
        val stored = """["second","first","second","third","first"]"""
        mainValues["SUB_IDS"] = stored

        assertEquals(listOf("second", "first", "third"), MmkvManager.decodeSubsList())
        assertEquals(stored, mainValues["SUB_IDS"])
        verify(main, never()).encode(any<String>(), any<String>())
    }

    @Test
    fun duplicateIndexEntriesProduceOnlyOneSubscriptionRow() {
        mainValues["SUB_IDS"] = """["b","a","b","a"]"""
        subValues["a"] = JsonUtil.toJson(SubscriptionItem(remarks = "Alpha"))
        subValues["b"] = JsonUtil.toJson(SubscriptionItem(remarks = "Beta"))

        val rows = MmkvManager.decodeSubscriptions()

        assertEquals(listOf("b", "a"), rows.map { it.guid })
        assertEquals(listOf("Beta", "Alpha"), rows.map { it.subscription.remarks })
    }

    @Test
    fun repeatedAndBlankNamesDoNotMergeDifferentSubscriptions() {
        mainValues["SUB_IDS"] = """["a","b","c","d"]"""
        listOf("a" to "Same", "b" to "Same", "c" to "", "d" to " ").forEach { (id, name) ->
            subValues[id] = JsonUtil.toJson(SubscriptionItem(remarks = name))
        }

        assertEquals(listOf("a", "b", "c", "d"), MmkvManager.decodeSubscriptions().map { it.guid })
    }

    @Test
    fun decodedIndexRemainsMutableAndCanBeSavedInANewOrder() {
        mainValues["SUB_IDS"] = """["a","b","a"]"""
        val ids = MmkvManager.decodeSubsList()
        ids.remove("a")
        ids.add(0, "c")
        MmkvManager.encodeSubsList(ids)

        assertEquals("""["c","b"]""", mainValues["SUB_IDS"])
        assertEquals(listOf("c", "b"), MmkvManager.decodeSubsList())
    }

    @Test
    fun missingBlankAndEmptyIndexesRemainEmpty() {
        assertEquals(emptyList<String>(), MmkvManager.decodeSubsList())
        listOf("", " ", "[]", "null").forEach { stored ->
            mainValues["SUB_IDS"] = stored
            assertEquals(emptyList<String>(), MmkvManager.decodeSubsList())
        }
    }

    @Test
    fun malformedIndexKeepsTheExistingEmptyFallback() {
        mockStatic(Log::class.java).use {
            mainValues["SUB_IDS"] = "{"
            assertEquals(emptyList<String>(), MmkvManager.decodeSubsList())
        }
    }

    @Test
    fun importWithoutSubscriptionKeepsDefaultGroupAndSelection() {
        val group = "SUB_SERVERS_$DEFAULT_SUBSCRIPTION_ID"
        storeGroup(group, "")

        assertEquals(1 to 0, importLink(""))

        val imported = profileValues.keys.single { it !in setOf("p1", "p2") }
        assertEquals("""["$imported","p1","p2"]""", mainValues[group])
        assertEquals("p2", mainValues["SELECTED_SERVER"])
        verify(profiles, never()).removeValuesForKeys(any())
    }

    @Test
    fun subscriptionUpdateStillReplacesItsProfiles() {
        storeGroup("SUB_SERVERS_a", "a")

        assertEquals(1 to 0, importLink("a"))

        val imported = profileValues.keys.single { it !in setOf("p1", "p2") }
        assertEquals("""["$imported"]""", mainValues["SUB_SERVERS_a"])
        assertEquals(imported, mainValues["SELECTED_SERVER"])
        verify(profiles).removeValuesForKeys(arrayOf("p1", "p2"))
    }

    @Test
    fun builtinSubscriptionIsInjectedOnce() {
        SettingsManager.ensureBuiltinSubscription("vless Warp (WireGuard)")

        val rows = MmkvManager.decodeSubscriptions()
        assertEquals(1, rows.size)
        val item = rows.single()
        assertEquals(AppConfig.BUILTIN_SUBSCRIPTION_ID, item.guid)
        assertEquals("vless Warp (WireGuard)", item.subscription.remarks)
        assertEquals(AppConfig.BUILTIN_SUBSCRIPTION_URL, item.subscription.url)
        assertTrue(item.subscription.autoUpdate)
        assertEquals(1440L, item.subscription.updateInterval)
        assertTrue(MmkvManager.decodeSettingsBool(AppConfig.PREF_BUILTIN_SUBSCRIPTION_ADDED))

        SettingsManager.ensureBuiltinSubscription("vless Warp (WireGuard)")
        assertEquals(1, MmkvManager.decodeSubscriptions().size)
    }

    @Test
    fun builtinSubscriptionDoesNotReviveAfterUserRemoval() {
        SettingsManager.ensureBuiltinSubscription("vless Warp (WireGuard)")
        subValues.remove(AppConfig.BUILTIN_SUBSCRIPTION_ID)
        mainValues["SUB_IDS"] = "[]"

        SettingsManager.ensureBuiltinSubscription("vless Warp (WireGuard)")

        assertTrue(MmkvManager.decodeSubscriptions().isEmpty())
    }

    @Test
    fun builtinSubscriptionSkipsWhenSameUrlAlreadyExists() {
        mainValues["SUB_IDS"] = """["custom"]"""
        subValues["custom"] = JsonUtil.toJson(
            SubscriptionItem(remarks = "Mine", url = AppConfig.BUILTIN_SUBSCRIPTION_URL)
        )

        SettingsManager.ensureBuiltinSubscription("vless Warp (WireGuard)")

        assertEquals(listOf("custom"), MmkvManager.decodeSubscriptions().map { it.guid })
    }

    @Test
    fun builtinWarpRemarkFormattingOnlyMatchesUpstreamWarpNames() {
        val format = "Warp 节点 %1\$s"
        assertEquals("Warp 节点 12", AngConfigManager.formatBuiltinWarpRemark("NiREvil-12", format))
        assertEquals(null, AngConfigManager.formatBuiltinWarpRemark("My WireGuard", format))
        assertEquals(null, AngConfigManager.formatBuiltinWarpRemark(null, format))
    }

    @Test
    fun builtinWarpNodeNamesAreLocalizedOnImport() {
        val app = mock<AngApplication>()
        whenever(app.getString(anyInt())).thenReturn("Warp Node %1\$s")
        AngApplication.application = app

        assertEquals(1 to 0, importLink(AppConfig.BUILTIN_SUBSCRIPTION_ID, WARP_LINK))

        val imported = profileValues.values.single()
        assertTrue(imported.contains("\"remarks\":\"Warp Node 7\""))
    }

    @Test
    fun otherSubscriptionsKeepOriginalWarpNames() {
        val app = mock<AngApplication>()
        whenever(app.getString(anyInt())).thenReturn("Warp Node %1\$s")
        AngApplication.application = app

        assertEquals(1 to 0, importLink("custom", WARP_LINK))

        val imported = profileValues.values.single()
        assertTrue(imported.contains("\"remarks\":\"NiREvil-7\""))
    }

    @Test
    fun builtinSubscriptionFallsBackAcrossMirrors() {
        val candidates = AngConfigManager.buildSubscriptionCandidateUrls(
            AppConfig.BUILTIN_SUBSCRIPTION_ID,
            AppConfig.BUILTIN_SUBSCRIPTION_URL
        )
        // Direct raw URL plus every configured mirror, with the stored URL kept somewhere in the list.
        assertTrue(candidates.contains(AppConfig.GITHUB_RAW_URL + AppConfig.BUILTIN_SUBSCRIPTION_RAW_PATH))
        AppConfig.APP_DOWNLOAD_MIRRORS.forEach { mirror ->
            assertTrue(candidates.contains(mirror + AppConfig.GITHUB_RAW_URL + AppConfig.BUILTIN_SUBSCRIPTION_RAW_PATH))
        }
        assertTrue(candidates.contains(AppConfig.BUILTIN_SUBSCRIPTION_URL))
        assertEquals(candidates.size, candidates.distinct().size)
    }

    @Test
    fun builtinSubscriptionPrefersFreshUpstreamSource() {
        val candidates = AngConfigManager.buildSubscriptionCandidateUrls(
            AppConfig.BUILTIN_SUBSCRIPTION_ID,
            AppConfig.BUILTIN_SUBSCRIPTION_URL
        )
        val upstreamRaw = AppConfig.GITHUB_RAW_URL + AppConfig.BUILTIN_SUBSCRIPTION_UPSTREAM_RAW_PATH
        assertTrue(candidates.contains(upstreamRaw))
        assertTrue(candidates.contains(AppConfig.BUILTIN_SUBSCRIPTION_URL))
        // The upstream source (and its mirrors) is tried before the stored fork URL.
        assertTrue(candidates.indexOf(upstreamRaw) < candidates.indexOf(AppConfig.BUILTIN_SUBSCRIPTION_URL))
        AppConfig.APP_DOWNLOAD_MIRRORS.forEach { mirror ->
            val mirrored = mirror + upstreamRaw
            assertTrue(candidates.contains(mirrored))
            assertTrue(candidates.indexOf(mirrored) < candidates.indexOf(upstreamRaw))
        }
    }

    @Test
    fun ordinarySubscriptionKeepsExactUrlWithoutMirrors() {
        val url = "https://example.com/sub"
        val candidates = AngConfigManager.buildSubscriptionCandidateUrls("custom", url)
        assertEquals(listOf(url), candidates)
    }

    private fun storeGroup(key: String, subscriptionId: String) {
        mainValues[key] = """["p1","p2"]"""
        mainValues["SELECTED_SERVER"] = "p2"
        listOf("p1", "p2").forEach { guid ->
            val profile = ProfileItem.create(EConfigType.VLESS).apply {
                this.subscriptionId = subscriptionId
                remarks = guid
            }
            profileValues[guid] = JsonUtil.toJson(profile)
        }
    }

    private fun importLink(subscriptionId: String, link: String = LINK): Pair<Int, Int> =
        mockStatic(Log::class.java).use {
            mockStatic(TextUtils::class.java).use {
                AngConfigManager.importBatchConfig(link, subscriptionId, append = false)
            }
        }

    companion object {
        private const val LINK =
            "vless://12345678-1234-1234-1234-1234567890ab@vless.example.com:443?type=tcp&encryption=none#Imported"
        private const val WARP_LINK =
            "wireguard://oANVI6A%2FmuwLMA0LNDm%2BGYD%2FdT8f8X3%2BlVVG6aamRF4%3D@8.6.112.133:859" +
                "?address=172.16.0.2/32&publickey=bmXOC%2BF1FxEMF9dyiK2H5%2F1SUtzH0JuVo51h2wPfgyo%3D" +
                "&reserved=244,155,131&dns=1.1.1.1&mtu=1280#NiREvil-7"

        // The inline mock maker cannot stub MMKV's native lock, unlock and removeValuesForKeys.
        private fun nativeSafeMock(): MMKV =
            Mockito.mock(MMKV::class.java, Mockito.withSettings().mockMaker(MockMakers.SUBCLASS))

        private val main: MMKV = nativeSafeMock()
        private val subs: MMKV = mock()
        private val settings: MMKV = mock()
        private val profiles: MMKV = nativeSafeMock()
        private val raws: MMKV = nativeSafeMock()
        private val affiliations: MMKV = nativeSafeMock()

        @BeforeAll
        @JvmStatic
        fun initializeHandles() {
            mockStatic(MMKV::class.java).use {
                it.`when`<MMKV> { MMKV.mmkvWithID("MAIN", MMKV.MULTI_PROCESS_MODE) }.thenReturn(main)
                it.`when`<MMKV> { MMKV.mmkvWithID("SUB", MMKV.MULTI_PROCESS_MODE) }.thenReturn(subs)
                it.`when`<MMKV> { MMKV.mmkvWithID("SETTING", MMKV.MULTI_PROCESS_MODE) }.thenReturn(settings)
                it.`when`<MMKV> { MMKV.mmkvWithID("PROFILE_FULL_CONFIG", MMKV.MULTI_PROCESS_MODE) }.thenReturn(profiles)
                it.`when`<MMKV> { MMKV.mmkvWithID("SERVER_RAW", MMKV.MULTI_PROCESS_MODE) }.thenReturn(raws)
                it.`when`<MMKV> { MMKV.mmkvWithID("SERVER_AFF", MMKV.MULTI_PROCESS_MODE) }.thenReturn(affiliations)
                MmkvManager.decodeSubscriptions()
                MmkvManager.decodeSettingsString("test-initialize")
                MmkvManager.decodeServerConfig("test-initialize")
                MmkvManager.decodeServerRaw("test-initialize")
                MmkvManager.decodeServerAffiliationInfo("test-initialize")
            }
        }
    }
}
