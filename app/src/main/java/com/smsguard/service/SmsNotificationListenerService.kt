package com.smsguard.service

import android.os.Bundle
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.app.KeyguardManager
import android.content.ComponentName
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.smsguard.app.appContainer
import com.smsguard.core.AppLogger

class SmsNotificationListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        AppLogger.info("SmsNotificationListener", "Notification listener connected")
        if (appContainer().settingsRepository.getSettings().monitoringEnabled) {
            runCatching { MonitorService.refresh(this) }
                .onFailure { throwable ->
                    AppLogger.warn("SmsNotificationListener", "Failed to refresh MonitorService on listener connection", throwable)
                }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        AppLogger.warn("SmsNotificationListener", "Notification listener disconnected; requesting rebind")
        runCatching {
            requestRebind(ComponentName(this, SmsNotificationListenerService::class.java))
        }.onFailure { throwable ->
            AppLogger.warn("SmsNotificationListener", "Notification listener rebind request failed", throwable)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        runCatching {
            val settings = appContainer().settingsRepository.getSettings()
            if (!settings.monitoringEnabled) {
                AppLogger.info("SmsNotificationListener", "Ignored notification because monitoring disabled")
                return
            }

            val defaultSmsPackage = Telephony.Sms.getDefaultSmsPackage(this)
            val extras = sbn.notification.extras
            val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
            val text = extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString().orEmpty().trim()
                .ifBlank {
                    extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
                }
            val powerManager = getSystemService(PowerManager::class.java)
            val keyguardManager = getSystemService(KeyguardManager::class.java)
            val logPackageName = displayPackageName(sbn.packageName)
            AppLogger.info(
                "SmsNotificationListener",
                "Posted package=$logPackageName category=${sbn.notification.category} interactive=${powerManager?.isInteractive} deviceLocked=${keyguardManager?.isDeviceLocked} title=$title text=$text",
            )

            val isSmsSource = SmsNotificationSourcePolicy.isRecognizedSmsSource(
                packageName = sbn.packageName,
                defaultSmsPackage = defaultSmsPackage,
            )
            if (!isSmsSource) {
                AppLogger.info(
                    "SmsNotificationListener",
                    "Ignored notification because source not recognized as sms package, package=$logPackageName defaultSmsPackage=$defaultSmsPackage",
                )
                return
            }

            val payload = extractPayload(extras)
            if (payload == null) {
                AppLogger.info("SmsNotificationListener", "Ignored notification because payload extraction returned null")
                return
            }

            val alertIntent = android.content.Intent(this, MonitorService::class.java)
                .setAction(MonitorService.ACTION_SMS_MATCH)
                .putExtra(MonitorService.EXTRA_SENDER, payload.sender)
                .putExtra(MonitorService.EXTRA_BODY, payload.body)
                .putExtra(MonitorService.EXTRA_RECEIVED_AT, System.currentTimeMillis())
                .putExtra(MonitorService.EXTRA_ORIGIN_PACKAGE, sbn.packageName)

            AppLogger.info(
                "SmsNotificationListener",
                "Dispatching sms candidate to MonitorService package=$logPackageName sender=${payload.sender} body=${payload.body}",
            )
            ContextCompat.startForegroundService(this, alertIntent)
        }.onFailure { throwable ->
            AppLogger.error("SmsNotificationListener", "Failed to process notification", throwable)
        }
    }

    private fun displayPackageName(packageName: String): String =
        if (packageName == this.packageName) {
            "<self>"
        } else {
            packageName
        }

    private fun extractPayload(extras: Bundle): NotificationPayload? {
        val title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val text = extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString().orEmpty().trim()
            .ifBlank {
                extras.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
            }
        if (text.isBlank()) {
            return null
        }
        return NotificationPayload(
            sender = title,
            body = text,
        )
    }

    private data class NotificationPayload(
        val sender: String,
        val body: String,
    )
}
