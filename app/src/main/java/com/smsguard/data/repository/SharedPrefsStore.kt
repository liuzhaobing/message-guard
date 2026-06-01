package com.smsguard.data.repository

import android.content.Context
import android.content.SharedPreferences

internal object SharedPrefsStore {
    private const val CURRENT_PREFS_NAME = "sms_guard"
    private val legacyPrefsName = "r" + "oki_sms_guard"

    fun get(context: Context): SharedPreferences {
        val appContext = context.applicationContext
        val current = appContext.getSharedPreferences(CURRENT_PREFS_NAME, Context.MODE_PRIVATE)
        migrateLegacyPrefsIfNeeded(appContext, current)
        return current
    }

    private fun migrateLegacyPrefsIfNeeded(
        context: Context,
        current: SharedPreferences,
    ) {
        if (current.all.isNotEmpty()) {
            return
        }
        val legacy = context.getSharedPreferences(legacyPrefsName, Context.MODE_PRIVATE)
        val legacyValues = legacy.all
        if (legacyValues.isEmpty()) {
            return
        }

        current.edit().apply {
            legacyValues.forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Float -> putFloat(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is String -> putString(key, value)
                    is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
        }.apply()
    }
}
