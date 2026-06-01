package com.smsguard.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsNotificationSourcePolicyTest {
    @Test
    fun `accepts current default sms package`() {
        assertTrue(
            SmsNotificationSourcePolicy.isRecognizedSmsSource(
                packageName = "com.example.sms",
                defaultSmsPackage = "com.example.sms",
            ),
        )
    }

    @Test
    fun `accepts known sms packages when default package is unavailable`() {
        assertTrue(
            SmsNotificationSourcePolicy.isRecognizedSmsSource(
                packageName = "com.android.mms",
                defaultSmsPackage = null,
            ),
        )
    }

    @Test
    fun `rejects non sms messaging apps to avoid false alerts`() {
        assertFalse(
            SmsNotificationSourcePolicy.isRecognizedSmsSource(
                packageName = "com.tencent.mm",
                defaultSmsPackage = null,
            ),
        )
    }
}
