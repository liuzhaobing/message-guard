package com.smsguard.data.repository

import android.content.Context
import com.smsguard.domain.model.AppSettings
import com.smsguard.domain.repository.SettingsRepository
import com.smsguard.domain.service.KeywordNormalizer

class SharedPrefsSettingsRepository(
    context: Context,
) : SettingsRepository {
    private val prefs = SharedPrefsStore.get(context)

    override fun getSettings(): AppSettings {
        val rawKeywords = readRawKeywords()
        return AppSettings(
            rawKeywords = rawKeywords,
            keywords = KeywordNormalizer.normalize(rawKeywords),
            monitoringEnabled = prefs.getBoolean(KEY_MONITORING_ENABLED, true),
        )
    }

    override fun saveKeywords(rawKeywords: String) {
        prefs.edit()
            .putString(KEY_KEYWORDS, KeywordNormalizer.sanitize(rawKeywords))
            .apply()
    }

    override fun setMonitoringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MONITORING_ENABLED, enabled).apply()
    }

    private fun readRawKeywords(): String {
        if (!prefs.contains(KEY_KEYWORDS)) {
            return KeywordNormalizer.DEFAULT_KEYWORDS_RAW
        }
        return prefs.getString(KEY_KEYWORDS, "").orEmpty()
    }

    companion object {
        private const val KEY_KEYWORDS = "keywords"
        private const val KEY_MONITORING_ENABLED = "monitoring_enabled"
    }
}
