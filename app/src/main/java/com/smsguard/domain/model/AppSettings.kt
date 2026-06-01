package com.smsguard.domain.model

data class AppSettings(
    val rawKeywords: String,
    val keywords: List<String>,
    val monitoringEnabled: Boolean,
    val duplicateSuppressionWindowMs: Long = 120_000L,
    val maxHistoryEntries: Int = 20,
)
