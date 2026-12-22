package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UpdateCheckerVersionTest {

    @Test
    fun suffixVersionIsNewerThanBareBase() {
        assertTrue(UpdateCheckerManager.compareVersions("2.4.7-1", "2.4.7") > 0)
        assertTrue(UpdateCheckerManager.compareVersions("2.4.7-2", "2.4.7-1") > 0)
        assertEquals(0, UpdateCheckerManager.compareVersions("2.4.7-1", "2.4.7-1"))
        assertTrue(UpdateCheckerManager.compareVersions("2.4.7-1", "2.4.7-2") < 0)
    }

    @Test
    fun baseVersionComparisonStillWins() {
        assertTrue(UpdateCheckerManager.compareVersions("2.4.8-1", "2.4.7-15") > 0)
        assertTrue(UpdateCheckerManager.compareVersions("2.5.0", "2.4.7-1") > 0)
        assertTrue(UpdateCheckerManager.compareVersions("2.4.7", "2.4.8") < 0)
    }
}
