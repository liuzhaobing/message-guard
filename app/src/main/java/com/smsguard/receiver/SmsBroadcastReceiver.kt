package com.smsguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.smsguard.app.appContainer
import com.smsguard.core.AppLogger
import com.smsguard.service.MonitorService
import com.smsguard.service.SmsCandidateProcessor

class SmsBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            AppLogger.info("SmsBroadcastReceiver", "Ignored unsupported action=${intent.action}")
            return
        }

        val settings = context.appContainer().settingsRepository.getSettings()
        if (!settings.monitoringEnabled) {
            AppLogger.info("SmsBroadcastReceiver", "Ignored SMS broadcast because monitoring disabled")
            return
        }

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent).toList()
        if (messages.isEmpty()) {
            AppLogger.warn("SmsBroadcastReceiver", "Ignored SMS broadcast because no PDU messages were parsed")
            return
        }

        val sender = messages.firstOrNull()?.displayOriginatingAddress.orEmpty()
        val body = messages.joinToString(separator = "") { it.displayMessageBody.orEmpty() }.trim()
        val receivedAt = messages.minOfOrNull { it.timestampMillis } ?: System.currentTimeMillis()
        AppLogger.info(
            "SmsBroadcastReceiver",
            "Received SMS broadcast parts=${messages.size} sender=$sender body=$body",
        )

        SmsCandidateProcessor.process(
            context = context,
            sender = sender,
            body = body,
            receivedAt = receivedAt,
            originPackage = ORIGIN,
        )
        refreshMonitorServiceBestEffort(context)
    }

    private fun refreshMonitorServiceBestEffort(context: Context) {
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, MonitorService::class.java).setAction(MonitorService.ACTION_REFRESH),
            )
        }.onFailure { throwable ->
            AppLogger.warn(
                "SmsBroadcastReceiver",
                "MonitorService refresh failed after SMS broadcast; direct alert path already ran",
                throwable,
            )
        }
    }

    companion object {
        private const val ORIGIN = "android.provider.Telephony.SMS_RECEIVED"
    }
}
