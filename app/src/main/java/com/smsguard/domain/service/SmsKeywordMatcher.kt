package com.smsguard.domain.service

class SmsKeywordMatcher {
    fun findMatchedKeyword(
        messageBody: String,
        keywords: List<String>,
    ): String? {
        if (messageBody.isBlank() || keywords.isEmpty()) {
            return null
        }

        return keywords.firstOrNull { keyword ->
            messageBody.contains(keyword, ignoreCase = true)
        }
    }
}
