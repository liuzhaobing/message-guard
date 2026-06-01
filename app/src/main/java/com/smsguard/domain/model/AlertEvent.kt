package com.smsguard.domain.model

data class AlertEvent(
    val id: String,
    val sender: String,
    val body: String,
    val matchedKeyword: String,
    val receivedAt: Long,
    val triggeredAt: Long,
    val fingerprint: String,
)
