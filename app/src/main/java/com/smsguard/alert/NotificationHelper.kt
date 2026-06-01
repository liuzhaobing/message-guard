package com.smsguard.alert

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.smsguard.AlarmActivity
import com.smsguard.MainActivity
import com.smsguard.R
import com.smsguard.core.AppLogger
import com.smsguard.domain.model.AlertEvent
import com.smsguard.receiver.AlarmActionReceiver

object NotificationHelper {
    const val MONITORING_NOTIFICATION_ID = 1001
    const val ALERT_NOTIFICATION_ID = 2001

    private const val MONITORING_CHANNEL_ID = "monitoring_channel"
    private const val ALERT_CHANNEL_ID = "alert_channel_116"

    const val EXTRA_SENDER = "extra_sender"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_RECEIVED_AT = "extra_received_at"
    const val EXTRA_MATCHED_KEYWORD = "extra_matched_keyword"
    const val EXTRA_ID = "extra_id"
    const val EXTRA_TRIGGERED_AT = "extra_triggered_at"
    const val EXTRA_FINGERPRINT = "extra_fingerprint"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                MONITORING_CHANNEL_ID,
                context.getString(R.string.monitoring_notification_title),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.monitoring_notification_text)
            },
        )

        val shouldBypassDnd = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            manager.isNotificationPolicyAccessGranted
        val existingAlertChannel = manager.getNotificationChannel(ALERT_CHANNEL_ID)
        if (existingAlertChannel != null && shouldBypassDnd && !existingAlertChannel.canBypassDnd()) {
            manager.deleteNotificationChannel(ALERT_CHANNEL_ID)
        }

        manager.createNotificationChannel(
            NotificationChannel(
                ALERT_CHANNEL_ID,
                context.getString(R.string.alert_notification_title),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.alert_notification_text)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setSound(null, null)
                enableVibration(false)
                if (shouldBypassDnd) {
                    setBypassDnd(true)
                }
            },
        )
    }

    fun buildMonitoringNotification(context: Context): android.app.Notification {
        ensureChannels(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getBroadcast(
            context,
            11,
            Intent(context, AlarmActionReceiver::class.java).setAction(AlarmActionReceiver.ACTION_STOP_MONITORING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(context, MONITORING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle(context.getString(R.string.monitoring_notification_title))
            .setContentText(context.getString(R.string.monitoring_notification_text))
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                R.drawable.ic_stat_alert,
                context.getString(R.string.stop_monitoring_action),
                stopIntent,
            )
            .build()
    }

    @SuppressLint("MissingPermission")
    fun showAlertNotification(context: Context, payload: AlertEvent) {
        ensureChannels(context)
        if (!canPostNotifications(context)) {
            AppLogger.warn("NotificationHelper", "Notification permission missing, skipped alert notification")
            return
        }
        AppLogger.info(
            "NotificationHelper",
            "Posting alert notification id=${payload.id} sender=${payload.sender} keyword=${payload.matchedKeyword}",
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(
                ALERT_NOTIFICATION_ID,
                buildAlertNotification(context, payload),
            )
        }.onFailure { throwable ->
            AppLogger.error("NotificationHelper", "Failed to notify alert", throwable)
        }
    }

    @SuppressLint("MissingPermission")
    fun cancelAlertNotification(context: Context) {
        if (!canPostNotifications(context)) {
            return
        }
        AppLogger.info("NotificationHelper", "Cancelling alert notification")
        runCatching {
            NotificationManagerCompat.from(context).cancel(ALERT_NOTIFICATION_ID)
        }.onFailure { throwable ->
            AppLogger.error("NotificationHelper", "Failed to cancel alert notification", throwable)
        }
    }

    @SuppressLint("MissingPermission")
    fun cancelMonitoringNotification(context: Context) {
        if (!canPostNotifications(context)) {
            return
        }
        AppLogger.info("NotificationHelper", "Cancelling monitoring notification")
        runCatching {
            NotificationManagerCompat.from(context).cancel(MONITORING_NOTIFICATION_ID)
        }.onFailure { throwable ->
            AppLogger.error("NotificationHelper", "Failed to cancel monitoring notification", throwable)
        }
    }

    private fun buildAlertNotification(context: Context, payload: AlertEvent): android.app.Notification {
        val creatorOptions = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic().apply {
                pendingIntentCreatorBackgroundActivityStartMode =
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            }.toBundle()
        } else {
            null
        }
        val fullScreenIntent = PendingIntent.getActivity(
            context,
            20,
            Intent(context, AlarmActivity::class.java)
                .putExtras(payload.asIntentExtras())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            creatorOptions,
        )
        val stopIntent = PendingIntent.getBroadcast(
            context,
            21,
            Intent(context, AlarmActionReceiver::class.java).setAction(AlarmActionReceiver.ACTION_STOP_ALERT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle(context.getString(R.string.alert_notification_title))
            .setContentText(payload.body)
            .setSubText(payload.sender.ifBlank { payload.matchedKeyword })
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenIntent)
            .setFullScreenIntent(fullScreenIntent, true)
            .addAction(
                R.drawable.ic_stat_alert,
                context.getString(R.string.stop_alert),
                stopIntent,
            )
            .build()
    }

    private fun AlertEvent.asIntentExtras(): android.os.Bundle =
        android.os.Bundle().apply {
            putString(EXTRA_ID, id)
            putString(EXTRA_SENDER, sender)
            putString(EXTRA_BODY, body)
            putLong(EXTRA_RECEIVED_AT, receivedAt)
            putString(EXTRA_MATCHED_KEYWORD, matchedKeyword)
            putLong(EXTRA_TRIGGERED_AT, triggeredAt)
            putString(EXTRA_FINGERPRINT, fingerprint)
        }

    private fun canPostNotifications(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
}
