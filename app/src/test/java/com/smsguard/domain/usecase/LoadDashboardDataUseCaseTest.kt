package com.smsguard.domain.usecase

import com.smsguard.domain.model.AlertEvent
import com.smsguard.domain.model.AppSettings
import com.smsguard.domain.model.SystemStatus
import com.smsguard.domain.repository.AlertRepository
import com.smsguard.domain.repository.SettingsRepository
import com.smsguard.domain.repository.SystemStatusRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadDashboardDataUseCaseTest {
    @Test
    fun `aggregates dashboard data from multiple repositories`() {
        val useCase = LoadDashboardDataUseCase(
            settingsRepository = object : SettingsRepository {
                override fun getSettings(): AppSettings = AppSettings(
                    rawKeywords = "交警\n立即驶离",
                    keywords = listOf("交警", "立即驶离"),
                    monitoringEnabled = true,
                )

                override fun saveKeywords(rawKeywords: String) = Unit

                override fun setMonitoringEnabled(enabled: Boolean) = Unit
            },
            alertRepository = object : AlertRepository {
                override fun getRecentAlerts(limit: Int): List<AlertEvent> = listOf(
                    AlertEvent(
                        id = "1",
                        sender = "12123",
                        body = "交警提醒：请立即驶离。",
                        matchedKeyword = "交警",
                        receivedAt = 1L,
                        triggeredAt = 2L,
                        fingerprint = "fp",
                    ),
                )

                override fun recordAlert(alertEvent: AlertEvent, maxEntries: Int) = Unit

                override fun clearRecentAlerts() = Unit

                override fun getActiveAlert(): AlertEvent? = null

                override fun setActiveAlert(alertEvent: AlertEvent?) = Unit

                override fun wasHandledRecently(
                    fingerprint: String,
                    nowMillis: Long,
                    suppressionWindowMs: Long,
                ): Boolean = false

                override fun rememberFingerprint(fingerprint: String, seenAtMillis: Long, maxEntries: Int) = Unit
            },
            systemStatusRepository = object : SystemStatusRepository {
                override fun getSystemStatus(): SystemStatus = SystemStatus(
                    smsObservationGranted = true,
                    notificationsGranted = false,
                    notificationAccessGranted = true,
                    dndAccessGranted = true,
                    batteryOptimizationIgnored = false,
                    fullScreenIntentGranted = true,
                )
            },
        )

        val result = useCase.execute()

        assertEquals("交警\n立即驶离", result.rawKeywords)
        assertTrue(result.monitoringEnabled)
        assertEquals(1, result.recentAlerts.size)
        assertFalse(result.systemStatus.notificationsGranted)
        assertTrue(result.systemStatus.dndAccessGranted)
    }
}
