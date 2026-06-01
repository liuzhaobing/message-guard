package com.smsguard.data.codec

import com.smsguard.domain.model.AlertEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AlertEventJsonCodecTest {
    @Test
    fun `alert event survives json round trip`() {
        val source = AlertEvent(
            id = "id-1",
            sender = "12123",
            body = "交警提醒：请立即驶离。",
            matchedKeyword = "交警",
            receivedAt = 1L,
            triggeredAt = 2L,
            fingerprint = "fingerprint",
        )

        val decoded = AlertEventJsonCodec.decode(AlertEventJsonCodec.encode(source))

        assertNotNull(decoded)
        assertEquals(source, decoded)
    }

    @Test
    fun `invalid alert json returns null instead of crashing`() {
        val decoded = AlertEventJsonCodec.decode("not-json")

        assertEquals(null, decoded)
    }

    @Test
    fun `invalid alert list json returns empty list instead of crashing`() {
        val decoded = AlertEventJsonCodec.decodeList("not-json")

        assertEquals(emptyList<AlertEvent>(), decoded)
    }
}
