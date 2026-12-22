package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UpdateCheckerMirrorTest {
    @Test
    fun updateCheckFallsBackToMirrorBeforeHttpProxy() {
        val apiUrl = AppConfig.APP_API_URL + "/latest"
        val requests = UpdateCheckerManager.buildUpdateCheckRequests(
            apiUrl = apiUrl,
            httpPort = 10809,
            proxyUsername = "u",
            proxyPassword = "p"
        )

        assertEquals(4, requests.size)
        assertEquals(apiUrl, requests[0].url)
        assertEquals(AppConfig.APP_DOWNLOAD_MIRROR + apiUrl, requests[1].url)
        assertEquals(0, requests[0].httpPort)
        assertEquals(0, requests[1].httpPort)
        assertEquals(apiUrl, requests[2].url)
        assertEquals(10809, requests[2].httpPort)
        assertEquals("u", requests[2].proxyUsername)
        assertEquals("p", requests[2].proxyPassword)
        assertEquals(AppConfig.APP_DOWNLOAD_MIRROR + apiUrl, requests[3].url)
        assertEquals(10809, requests[3].httpPort)
    }
}
