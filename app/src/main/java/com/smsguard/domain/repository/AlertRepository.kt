package com.smsguard.domain.repository

import com.smsguard.domain.model.AlertEvent

interface AlertRepository {
    fun getRecentAlerts(limit: Int): List<AlertEvent>

    fun recordAlert(alertEvent: AlertEvent, maxEntries: Int)

    fun clearRecentAlerts()

    fun getActiveAlert(): AlertEvent?

    fun setActiveAlert(alertEvent: AlertEvent?)

    fun wasHandledRecently(
        fingerprint: String,
        nowMillis: Long,
        suppressionWindowMs: Long,
    ): Boolean

    fun rememberFingerprint(
        fingerprint: String,
        seenAtMillis: Long,
        maxEntries: Int,
    )
}
