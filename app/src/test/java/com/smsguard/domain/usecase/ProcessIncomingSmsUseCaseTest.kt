package com.smsguard.domain.usecase

import com.smsguard.domain.model.AlertEvent
import com.smsguard.domain.model.AppSettings
import com.smsguard.domain.model.IncomingSms
import com.smsguard.domain.repository.AlertRepository
import com.smsguard.domain.repository.SettingsRepository
import com.smsguard.domain.service.SmsKeywordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessIncomingSmsUseCaseTest {
    private val settingsRepository = FakeSettingsRepository()
    private val alertRepository = FakeAlertRepository()
    private val useCase = ProcessIncomingSmsUseCase(
        settingsRepository = settingsRepository,
        alertRepository = alertRepository,
        smsKeywordMatcher = SmsKeywordMatcher(),
        nowProvider = { 1_717_000_000_000L },
    )

    @Test
    fun `does not trigger when sms has no keyword`() {
        val result = useCase.execute(
            IncomingSms(
                sender = "10086",
                body = "您的套餐已生效。",
                receivedAt = 1_717_000_000_000L,
            ),
        )

        assertTrue(result is ProcessIncomingSmsUseCase.Result.Ignored.NoKeywordMatch)
        assertTrue(alertRepository.recordedAlerts.isEmpty())
    }

    @Test
    fun `does not trigger when monitoring is disabled`() {
        settingsRepository.setMonitoringEnabled(false)

        val result = useCase.execute(
            IncomingSms(
                sender = "12123",
                body = "交警提醒：请立即驶离。",
                receivedAt = 1_717_000_000_000L,
            ),
        )

        assertTrue(result is ProcessIncomingSmsUseCase.Result.Ignored.MonitoringDisabled)
        assertTrue(alertRepository.recordedAlerts.isEmpty())
    }

    @Test
    fun `triggers alert only when keyword matches`() {
        val result = useCase.execute(
            IncomingSms(
                sender = "12123",
                body = "交警提醒：请立即驶离。",
                receivedAt = 1_717_000_000_000L,
            ),
        )

        assertTrue(result is ProcessIncomingSmsUseCase.Result.Triggered)
        assertEquals(1, alertRepository.recordedAlerts.size)
        assertEquals("交警", alertRepository.recordedAlerts.first().matchedKeyword)
    }

    @Test
    fun `duplicate sms within suppression window is ignored`() {
        val sms = IncomingSms(
            sender = "12123",
            body = "交警提醒：请立即驶离。",
            receivedAt = 1_717_000_000_000L,
        )

        useCase.execute(sms)
        val duplicateResult = useCase.execute(sms)

        assertTrue(duplicateResult is ProcessIncomingSmsUseCase.Result.Ignored.DuplicateMessage)
        assertEquals(1, alertRepository.recordedAlerts.size)
    }

    private class FakeSettingsRepository : SettingsRepository {
        private var settings = AppSettings(
            rawKeywords = "交警\n立即驶离",
            keywords = listOf("交警", "立即驶离"),
            monitoringEnabled = true,
        )

        override fun getSettings(): AppSettings = settings

        override fun saveKeywords(rawKeywords: String) {
            settings = settings.copy(rawKeywords = rawKeywords)
        }

        override fun setMonitoringEnabled(enabled: Boolean) {
            settings = settings.copy(monitoringEnabled = enabled)
        }
    }

    private class FakeAlertRepository : AlertRepository {
        val recordedAlerts = mutableListOf<AlertEvent>()
        private var activeAlert: AlertEvent? = null
        private val fingerprints = mutableMapOf<String, Long>()

        override fun getRecentAlerts(limit: Int): List<AlertEvent> = recordedAlerts.take(limit)

        override fun recordAlert(alertEvent: AlertEvent, maxEntries: Int) {
            recordedAlerts.add(0, alertEvent)
        }

        override fun clearRecentAlerts() {
            recordedAlerts.clear()
        }

        override fun getActiveAlert(): AlertEvent? = activeAlert

        override fun setActiveAlert(alertEvent: AlertEvent?) {
            activeAlert = alertEvent
        }

        override fun wasHandledRecently(
            fingerprint: String,
            nowMillis: Long,
            suppressionWindowMs: Long,
        ): Boolean =
            fingerprints[fingerprint]?.let { nowMillis - it <= suppressionWindowMs } == true

        override fun rememberFingerprint(
            fingerprint: String,
            seenAtMillis: Long,
            maxEntries: Int,
        ) {
            fingerprints[fingerprint] = seenAtMillis
        }
    }
}
