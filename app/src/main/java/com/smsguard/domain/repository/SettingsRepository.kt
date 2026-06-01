package com.smsguard.domain.repository

import com.smsguard.domain.model.AppSettings

interface SettingsRepository {
    fun getSettings(): AppSettings

    fun saveKeywords(rawKeywords: String)

    fun setMonitoringEnabled(enabled: Boolean)
}
