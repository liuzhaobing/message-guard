package com.smsguard.data.codec

import com.smsguard.domain.model.AlertEvent
import org.json.JSONArray
import org.json.JSONObject

object AlertEventJsonCodec {
    fun encode(alertEvent: AlertEvent): String =
        JSONObject()
            .put("id", alertEvent.id)
            .put("sender", alertEvent.sender)
            .put("body", alertEvent.body)
            .put("matchedKeyword", alertEvent.matchedKeyword)
            .put("receivedAt", alertEvent.receivedAt)
            .put("triggeredAt", alertEvent.triggeredAt)
            .put("fingerprint", alertEvent.fingerprint)
            .toString()

    fun decode(raw: String?): AlertEvent? {
        if (raw.isNullOrBlank()) {
            return null
        }
        return runCatching {
            val json = JSONObject(raw)
            AlertEvent(
                id = json.getString("id"),
                sender = json.optString("sender"),
                body = json.optString("body"),
                matchedKeyword = json.optString("matchedKeyword"),
                receivedAt = json.optLong("receivedAt"),
                triggeredAt = json.optLong("triggeredAt"),
                fingerprint = json.optString("fingerprint"),
            )
        }.getOrNull()
    }

    fun encodeList(alertEvents: List<AlertEvent>): String =
        JSONArray().apply {
            alertEvents.forEach { put(JSONObject(encode(it))) }
        }.toString()

    fun decodeList(raw: String?): List<AlertEvent> {
        if (raw.isNullOrBlank()) {
            return emptyList()
        }

        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = decode(array.optJSONObject(index)?.toString())
                    if (item != null) {
                        add(item)
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
