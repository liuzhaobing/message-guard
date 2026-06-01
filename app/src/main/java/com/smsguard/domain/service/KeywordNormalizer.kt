package com.smsguard.domain.service

object KeywordNormalizer {
    const val DEFAULT_KEYWORDS_RAW = "交警\n未按规定停放\n立即驶离"

    fun normalize(rawKeywords: String): List<String> =
        rawKeywords.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    fun sanitize(rawKeywords: String): String =
        normalize(rawKeywords).joinToString(separator = "\n")
}
