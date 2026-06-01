package com.smsguard.domain.model

data class DashboardData(
    val rawKeywords: String,
    val monitoringEnabled: Boolean,
    val recentAlerts: List<AlertEvent>,
    val systemStatus: SystemStatus,
)
