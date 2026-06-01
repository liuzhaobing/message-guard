package com.smsguard.domain.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AlertFingerprintTest {
    @Test
    fun `normalizes sender spacing across sms broadcast and notification routes`() {
        val fromBroadcast = AlertFingerprint.create(
            sender = "13183857338",
            body = "【四川交警】请立即驶离。",
        )
        val fromNotification = AlertFingerprint.create(
            sender = "131 8385 7338",
            body = "【四川交警】请立即驶离。",
        )

        assertEquals(fromBroadcast, fromNotification)
    }

    @Test
    fun `normalizes leading notification aggregate count`() {
        val fromBroadcast = AlertFingerprint.create(
            sender = "13183857338",
            body = "【四川交警】请立即驶离。",
        )
        val fromNotification = AlertFingerprint.create(
            sender = "13183857338",
            body = "[2 条]【四川交警】请立即驶离。",
        )

        assertEquals(fromBroadcast, fromNotification)
    }

    @Test
    fun `keeps different message bodies distinct`() {
        val first = AlertFingerprint.create(
            sender = "13183857338",
            body = "【四川交警】请立即驶离。",
        )
        val second = AlertFingerprint.create(
            sender = "13183857338",
            body = "【四川交警】请联系处理。",
        )

        assertNotEquals(first, second)
    }
}
