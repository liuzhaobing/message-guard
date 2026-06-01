package com.smsguard.domain.service

import java.security.MessageDigest

object AlertFingerprint {
    fun create(
        sender: String,
        body: String,
    ): String {
        val source = normalizeSender(sender) + "|" + normalizeBody(body)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(source.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private fun normalizeSender(sender: String): String =
        sender.trim().replace(Regex("\\s+"), "")

    private fun normalizeBody(body: String): String =
        body.trim().replace(Regex("^\\[\\d+\\s*条]\\s*"), "")
}
