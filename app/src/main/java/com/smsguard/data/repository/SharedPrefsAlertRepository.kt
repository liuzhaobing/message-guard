package com.smsguard.data.repository

import android.content.Context
import com.smsguard.data.codec.AlertEventJsonCodec
import com.smsguard.domain.model.AlertEvent
import com.smsguard.domain.repository.AlertRepository
import org.json.JSONArray
import org.json.JSONObject

class SharedPrefsAlertRepository(
    context: Context,
    private val alertEventJsonCodec: AlertEventJsonCodec,
) : AlertRepository {
    private val prefs = SharedPrefsStore.get(context)
    private val lock = Any()

    override fun getRecentAlerts(limit: Int): List<AlertEvent> =
        synchronized(lock) {
            alertEventJsonCodec.decodeList(prefs.getString(KEY_ALERT_HISTORY, null)).take(limit)
        }

    override fun recordAlert(
        alertEvent: AlertEvent,
        maxEntries: Int,
    ) {
        synchronized(lock) {
            val updated = buildList {
                add(alertEvent)
                addAll(
                    alertEventJsonCodec.decodeList(prefs.getString(KEY_ALERT_HISTORY, null))
                        .filterNot { it.id == alertEvent.id },
                )
            }.take(maxEntries)

            prefs.edit()
                .putString(KEY_ALERT_HISTORY, alertEventJsonCodec.encodeList(updated))
                .apply()
        }
    }

    override fun clearRecentAlerts() {
        synchronized(lock) {
            prefs.edit().remove(KEY_ALERT_HISTORY).apply()
        }
    }

    override fun getActiveAlert(): AlertEvent? =
        synchronized(lock) {
            alertEventJsonCodec.decode(prefs.getString(KEY_ACTIVE_ALERT, null))
        }

    override fun setActiveAlert(alertEvent: AlertEvent?) {
        synchronized(lock) {
            prefs.edit().apply {
                if (alertEvent == null) {
                    remove(KEY_ACTIVE_ALERT)
                } else {
                    putString(KEY_ACTIVE_ALERT, alertEventJsonCodec.encode(alertEvent))
                }
            }.apply()
        }
    }

    override fun wasHandledRecently(
        fingerprint: String,
        nowMillis: Long,
        suppressionWindowMs: Long,
    ): Boolean =
        synchronized(lock) {
            decodeFingerprints().any { item ->
                item.fingerprint == fingerprint && nowMillis - item.seenAtMillis <= suppressionWindowMs
            }
        }

    override fun rememberFingerprint(
        fingerprint: String,
        seenAtMillis: Long,
        maxEntries: Int,
    ) {
        synchronized(lock) {
            val updated = buildList {
                add(FingerprintEntry(fingerprint, seenAtMillis))
                addAll(
                    decodeFingerprints().filterNot { it.fingerprint == fingerprint },
                )
            }.take(maxEntries)

            prefs.edit()
                .putString(KEY_FINGERPRINT_LEDGER, encodeFingerprints(updated))
                .apply()
        }
    }

    private fun decodeFingerprints(): List<FingerprintEntry> {
        val raw = prefs.getString(KEY_FINGERPRINT_LEDGER, null).orEmpty()
        if (raw.isBlank()) {
            return emptyList()
        }

        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        FingerprintEntry(
                            fingerprint = item.optString("fingerprint"),
                            seenAtMillis = item.optLong("seenAtMillis"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeFingerprints(entries: List<FingerprintEntry>): String =
        JSONArray().apply {
            entries.forEach { entry ->
                put(
                    JSONObject()
                        .put("fingerprint", entry.fingerprint)
                        .put("seenAtMillis", entry.seenAtMillis),
                )
            }
        }.toString()

    private data class FingerprintEntry(
        val fingerprint: String,
        val seenAtMillis: Long,
    )

    companion object {
        private const val KEY_ALERT_HISTORY = "alert_history"
        private const val KEY_ACTIVE_ALERT = "active_alert"
        private const val KEY_FINGERPRINT_LEDGER = "fingerprint_ledger"
    }
}
