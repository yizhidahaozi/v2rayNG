package com.v2ray.ang.handler

import com.v2ray.ang.enums.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AppLocaleManagerTest {

    @Test
    fun defaultLanguage_isSimplifiedChinese() {
        assertEquals(Language.CHINA, DEFAULT_LANGUAGE)
    }
}
