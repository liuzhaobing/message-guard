package com.smsguard.domain.usecase

import com.smsguard.domain.model.DashboardData
import com.smsguard.domain.repository.AlertRepository
import com.smsguard.domain.repository.SettingsRepository
import com.smsguard.domain.repository.SystemStatusRepository

class LoadDashboardDataUseCase(
    private val settingsRepository: SettingsRepository,
    private val alertRepository: AlertRepository,
    private val systemStatusRepository: SystemStatusRepository,
) {
    fun execute(): DashboardData {
        val settings = settingsRepository.getSettings()
        return DashboardData(
            rawKeywords = settings.rawKeywords,
            monitoringEnabled = settings.monitoringEnabled,
            recentAlerts = alertRepository.getRecentAlerts(limit = 5),
            systemStatus = systemStatusRepository.getSystemStatus(),
        )
    }
}
