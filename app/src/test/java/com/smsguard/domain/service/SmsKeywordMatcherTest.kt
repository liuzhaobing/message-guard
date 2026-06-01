package com.smsguard.domain.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsKeywordMatcherTest {
    private val matcher = SmsKeywordMatcher()

    @Test
    fun `matches only configured keywords`() {
        val matchedKeyword = matcher.findMatchedKeyword(
            messageBody = "【交警】请立即驶离。",
            keywords = listOf("交警", "立即驶离"),
        )

        assertEquals("交警", matchedKeyword)
    }

    @Test
    fun `does not match unrelated sms`() {
        val matchedKeyword = matcher.findMatchedKeyword(
            messageBody = "您的验证码为 123456，请勿泄露。",
            keywords = listOf("交警", "立即驶离"),
        )

        assertNull(matchedKeyword)
    }

    @Test
    fun `matching ignores case`() {
        val matchedKeyword = matcher.findMatchedKeyword(
            messageBody = "MOVE YOUR CAR NOW",
            keywords = listOf("move your car"),
        )

        assertEquals("move your car", matchedKeyword)
    }

    @Test
    fun `any one keyword match should trigger`() {
        val matchedKeyword = matcher.findMatchedKeyword(
            messageBody = "交警提示：请立即驶离。",
            keywords = listOf("未按规定停放", "立即驶离"),
        )

        assertEquals("立即驶离", matchedKeyword)
    }
}
