package com.smsguard.domain.service

import org.junit.Assert.assertEquals
import org.junit.Test

class KeywordNormalizerTest {
    @Test
    fun `normalize trims empties and deduplicates`() {
        val keywords = KeywordNormalizer.normalize(" 交警 \n\n立即驶离\n交警\n  ")

        assertEquals(listOf("交警", "立即驶离"), keywords)
    }

    @Test
    fun `sanitize emits stable newline separated payload`() {
        val raw = " 交警 \n立即驶离\n交警 "

        assertEquals("交警\n立即驶离", KeywordNormalizer.sanitize(raw))
    }

    @Test
    fun `default keywords match new product defaults`() {
        assertEquals(
            "交警\n未按规定停放\n立即驶离",
            KeywordNormalizer.DEFAULT_KEYWORDS_RAW,
        )
    }
}
