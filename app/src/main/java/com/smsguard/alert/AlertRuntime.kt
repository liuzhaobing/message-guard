package com.smsguard.alert

import android.app.ActivityOptions
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.app.KeyguardManager
import android.os.Build
import android.os.PowerManager
import com.smsguard.core.AppLogger
import com.smsguard.domain.model.AlertEvent
import com.smsguard.domain.repository.AlertRepository
import com.smsguard.AlarmActivity
import com.smsguard.receiver.AlertEscalationReceiver

class AlertRuntime(
    private val context: Context,
    private val alertRepository: AlertRepository,
) {
    @Volatile
    private var inMemoryActiveAlert: AlertEvent? = null

    fun trigger(alertEvent: AlertEvent) {
        if (currentAlert()?.fingerprint == alertEvent.fingerprint && AlertPlayer.isPlaying()) {
            AppLogger.info("AlertRuntime", "Skipped duplicate trigger for fingerprint=${alertEvent.fingerprint}")
            return
        }
        AppLogger.info(
            "AlertRuntime",
            "Triggering alert id=${alertEvent.id} sender=${alertEvent.sender} keyword=${alertEvent.matchedKeyword}",
        )
        inMemoryActiveAlert = alertEvent
        alertRepository.setActiveAlert(alertEvent)
        runAlertStep("start alert player") { AlertPlayer.start(context) }
        runAlertStep("show alert notification") { NotificationHelper.showAlertNotification(context, alertEvent) }
        runAlertStep("launch alarm activity") { launchAlarmActivity(alertEvent) }
        runAlertStep("schedule fallback escalation") { scheduleFallbackEscalation(alertEvent) }
    }

    fun stop() {
        AppLogger.info("AlertRuntime", "Stopping active alert")
        val activeFingerprint = currentAlert()?.fingerprint.orEmpty()
        inMemoryActiveAlert = null
        alertRepository.setActiveAlert(null)
        runCatching {
            AlertPlayer.stop()
            NotificationHelper.cancelAlertNotification(context)
            cancelFallbackEscalation(activeFingerprint)
        }.onFailure { throwable ->
            AppLogger.error("AlertRuntime", "Failed to stop alert", throwable)
        }
    }

    fun recoverIfNeeded() {
        val activeAlert = currentAlert() ?: return
        AppLogger.info("AlertRuntime", "Recovering active alert id=${activeAlert.id}")
        if (System.currentTimeMillis() - activeAlert.triggeredAt > ACTIVE_ALERT_MAX_AGE_MS) {
            stop()
            return
        }
        if (AlertPlayer.isPlaying()) {
            NotificationHelper.showAlertNotification(context, activeAlert)
            return
        }
        trigger(activeAlert)
    }

    fun currentAlert(): AlertEvent? =
        inMemoryActiveAlert ?: alertRepository.getActiveAlert()?.also {
            inMemoryActiveAlert = it
        }

    fun rePresentIfActive(expectedFingerprint: String, attempt: Int) {
        val activeAlert = currentAlert()
        if (activeAlert == null) {
            AppLogger.info("AlertRuntime", "Fallback skipped because no active alert")
            return
        }
        if (expectedFingerprint.isNotBlank() && activeAlert.fingerprint != expectedFingerprint) {
            AppLogger.info(
                "AlertRuntime",
                "Fallback skipped because active fingerprint=${activeAlert.fingerprint} != expected=$expectedFingerprint",
            )
            return
        }
        AppLogger.info("AlertRuntime", "Fallback escalation re-presenting active alert attempt=$attempt")
        runAlertStep("re-show alert notification") { NotificationHelper.showAlertNotification(context, activeAlert) }
        runAlertStep("re-launch alarm activity") { launchAlarmActivity(activeAlert) }
    }

    fun markPresented(fingerprint: String) {
        if (fingerprint.isBlank()) {
            return
        }
        val activeAlert = currentAlert() ?: return
        if (activeAlert.fingerprint != fingerprint) {
            return
        }
        cancelFallbackEscalation(fingerprint)
        AppLogger.info("AlertRuntime", "Alarm activity presented; cancelled fallback escalation fingerprint=$fingerprint")
    }

    companion object {
        private const val ACTIVE_ALERT_MAX_AGE_MS = 15 * 60 * 1000L
        private val FALLBACK_DELAYS_MS = listOf(2_000L, 5_000L, 10_000L, 20_000L)
        private const val FALLBACK_REQUEST_CODE_BASE = 31
    }

    private fun runAlertStep(
        stepName: String,
        block: () -> Unit,
    ) {
        runCatching(block).onFailure { throwable ->
            AppLogger.error("AlertRuntime", "Failed to $stepName", throwable)
        }
    }

    private fun launchAlarmActivity(alertEvent: AlertEvent) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        AppLogger.info(
            "AlertRuntime",
            "Launching alarm activity interactive=${powerManager.isInteractive} deviceLocked=${keyguardManager.isDeviceLocked}",
        )
        val intent = Intent(context, AlarmActivity::class.java)
            .putExtra(NotificationHelper.EXTRA_ID, alertEvent.id)
            .putExtra(NotificationHelper.EXTRA_SENDER, alertEvent.sender)
            .putExtra(NotificationHelper.EXTRA_BODY, alertEvent.body)
            .putExtra(NotificationHelper.EXTRA_RECEIVED_AT, alertEvent.receivedAt)
            .putExtra(NotificationHelper.EXTRA_MATCHED_KEYWORD, alertEvent.matchedKeyword)
            .putExtra(NotificationHelper.EXTRA_TRIGGERED_AT, alertEvent.triggeredAt)
            .putExtra(NotificationHelper.EXTRA_FINGERPRINT, alertEvent.fingerprint)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        val creatorOptions = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic().apply {
                pendingIntentCreatorBackgroundActivityStartMode =
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }.toBundle()
        } else {
            null
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            29,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            creatorOptions,
        )

        val senderOptions = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic().apply {
                pendingIntentBackgroundActivityStartMode =
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }.toBundle()
        } else {
            null
        }

        runCatching {
            pendingIntent.send(context, 0, null, null, null, null, senderOptions)
            AppLogger.info("AlertRuntime", "Requested alarm activity launch via PendingIntent")
        }.onFailure { throwable ->
            AppLogger.warn("AlertRuntime", "PendingIntent launch failed, falling back to startActivity", throwable)
            runCatching { context.startActivity(intent) }
                .onFailure { fallback ->
                    AppLogger.error("AlertRuntime", "Fallback startActivity failed", fallback)
                }
                .onSuccess {
                    AppLogger.info("AlertRuntime", "Fallback startActivity requested")
                }
        }
    }

    private fun scheduleFallbackEscalation(alertEvent: AlertEvent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        FALLBACK_DELAYS_MS.forEachIndexed { index, delay ->
            val pendingIntent = fallbackPendingIntent(
                fingerprint = alertEvent.fingerprint,
                attempt = index + 1,
            )
            val triggerAt = System.currentTimeMillis() + delay
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            AppLogger.info("AlertRuntime", "Scheduled fallback escalation attempt=${index + 1} at=$triggerAt")
        }
    }

    private fun cancelFallbackEscalation(activeFingerprint: String) {
        if (activeFingerprint.isBlank()) {
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        FALLBACK_DELAYS_MS.forEachIndexed { index, _ ->
            val pendingIntent = fallbackPendingIntent(
                fingerprint = activeFingerprint,
                attempt = index + 1,
            )
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        AppLogger.info("AlertRuntime", "Cancelled all fallback escalations")
    }

    private fun fallbackPendingIntent(
        fingerprint: String,
        attempt: Int,
    ): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            FALLBACK_REQUEST_CODE_BASE + attempt,
            Intent(context, AlertEscalationReceiver::class.java)
                .putExtra(AlertEscalationReceiver.EXTRA_FINGERPRINT, fingerprint)
                .putExtra(AlertEscalationReceiver.EXTRA_ATTEMPT, attempt),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
