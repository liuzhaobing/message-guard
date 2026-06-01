package com.smsguard.domain.model

data class SystemStatus(
    val smsObservationGranted: Boolean,
    val notificationsGranted: Boolean,
    val notificationAccessGranted: Boolean,
    val dndAccessGranted: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val fullScreenIntentGranted: Boolean,
)
