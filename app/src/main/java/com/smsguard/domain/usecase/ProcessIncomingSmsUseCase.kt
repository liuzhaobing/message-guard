package com.smsguard.domain.usecase

import com.smsguard.domain.model.AlertEvent
import com.smsguard.domain.model.IncomingSms
import com.smsguard.domain.repository.AlertRepository
import com.smsguard.domain.repository.SettingsRepository
import com.smsguard.domain.service.AlertFingerprint
import com.smsguard.domain.service.SmsKeywordMatcher

class ProcessIncomingSmsUseCase(
    private val settingsRepository: SettingsRepository,
    private val alertRepository: AlertRepository,
    private val smsKeywordMatcher: SmsKeywordMatcher,
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    fun execute(incomingSms: IncomingSms): Result {
        val settings = settingsRepository.getSettings()
        if (!settings.monitoringEnabled) {
            return Result.Ignored.MonitoringDisabled
        }

        val matchedKeyword = smsKeywordMatcher.findMatchedKeyword(
            messageBody = incomingSms.body,
            keywords = settings.keywords,
        ) ?: return Result.Ignored.NoKeywordMatch

        val fingerprint = AlertFingerprint.create(
            sender = incomingSms.sender,
            body = incomingSms.body,
        )
        val now = nowProvider()
        if (alertRepository.wasHandledRecently(fingerprint, now, settings.duplicateSuppressionWindowMs)) {
            return Result.Ignored.DuplicateMessage
        }

        val alertEvent = AlertEvent(
            id = "$fingerprint-$now",
            sender = incomingSms.sender,
            body = incomingSms.body,
            matchedKeyword = matchedKeyword,
            receivedAt = incomingSms.receivedAt,
            triggeredAt = now,
            fingerprint = fingerprint,
        )

        alertRepository.rememberFingerprint(
            fingerprint = fingerprint,
            seenAtMillis = now,
            maxEntries = settings.maxHistoryEntries,
        )
        alertRepository.recordAlert(
            alertEvent = alertEvent,
            maxEntries = settings.maxHistoryEntries,
        )
        alertRepository.setActiveAlert(alertEvent)

        return Result.Triggered(alertEvent)
    }

    sealed interface Result {
        data class Triggered(
            val alertEvent: AlertEvent,
        ) : Result

        sealed interface Ignored : Result {
            data object MonitoringDisabled : Ignored

            data object NoKeywordMatch : Ignored

            data object DuplicateMessage : Ignored
        }
    }
}
