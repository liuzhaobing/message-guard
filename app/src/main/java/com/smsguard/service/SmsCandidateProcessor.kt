package com.smsguard.service

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import com.smsguard.app.appContainer
import com.smsguard.core.AppLogger
import com.smsguard.domain.model.IncomingSms
import com.smsguard.domain.usecase.ProcessIncomingSmsUseCase

object SmsCandidateProcessor {
    fun process(
        context: Context,
        sender: String,
        body: String,
        receivedAt: Long,
        originPackage: String,
    ) {
        if (body.isBlank()) {
            AppLogger.warn("SmsCandidateProcessor", "Ignored SMS with empty body origin=$originPackage")
            return
        }

        val appContext = context.applicationContext
        val appContainer = appContext.appContainer()
        val powerManager = appContext.getSystemService(PowerManager::class.java)
        val keyguardManager = appContext.getSystemService(KeyguardManager::class.java)
        AppLogger.info(
            "SmsCandidateProcessor",
            "Processing sms candidate sender=$sender origin=$originPackage interactive=${powerManager?.isInteractive} deviceLocked=${keyguardManager?.isDeviceLocked} body=$body",
        )

        val result = appContainer.processIncomingSmsUseCase.execute(
            IncomingSms(
                sender = sender,
                body = body,
                receivedAt = receivedAt,
            ),
        )

        when (result) {
            is ProcessIncomingSmsUseCase.Result.Triggered -> {
                appContainer.alertRuntime.trigger(result.alertEvent)
                AppLogger.info(
                    "SmsCandidateProcessor",
                    "Triggered alert for sender=${result.alertEvent.sender} keyword=${result.alertEvent.matchedKeyword} fingerprint=${result.alertEvent.fingerprint} origin=$originPackage",
                )
            }

            ProcessIncomingSmsUseCase.Result.Ignored.DuplicateMessage ->
                AppLogger.info(
                    "SmsCandidateProcessor",
                    "Ignored duplicated SMS candidate sender=$sender origin=$originPackage",
                )

            ProcessIncomingSmsUseCase.Result.Ignored.MonitoringDisabled ->
                AppLogger.info("SmsCandidateProcessor", "Ignored SMS because monitoring is disabled origin=$originPackage")

            ProcessIncomingSmsUseCase.Result.Ignored.NoKeywordMatch ->
                AppLogger.info(
                    "SmsCandidateProcessor",
                    "Ignored SMS because no configured keyword matched sender=$sender origin=$originPackage configured=${appContainer.settingsRepository.getSettings().keywords}",
                )
        }
    }
}
