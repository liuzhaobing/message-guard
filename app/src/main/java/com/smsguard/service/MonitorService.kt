package com.smsguard.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.service.notification.NotificationListenerService
import androidx.core.content.ContextCompat
import com.smsguard.app.appContainer
import com.smsguard.alert.NotificationHelper
import com.smsguard.core.AppLogger

class MonitorService : Service() {
    private var isStopping = false
    private val appContainer by lazy { appContainer() }

    override fun onCreate() {
        super.onCreate()
        AppLogger.info("MonitorService", "onCreate")
        NotificationHelper.ensureChannels(this)
        requestNotificationListenerRebind()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NotificationHelper.MONITORING_NOTIFICATION_ID,
            NotificationHelper.buildMonitoringNotification(this),
        )

        return runCatching {
            when (intent?.action) {
                ACTION_STOP_MONITORING -> {
                    isStopping = true
                    appContainer.settingsRepository.setMonitoringEnabled(false)
                    appContainer.alertRuntime.stop()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    START_NOT_STICKY
                }

                ACTION_SMS_MATCH -> {
                    handleIncomingSms(intent)
                    START_NOT_STICKY
                }

                ACTION_START,
                ACTION_REFRESH,
                null,
                -> {
                    appContainer.alertRuntime.recoverIfNeeded()
                    START_STICKY
                }

                else -> {
                    AppLogger.warn("MonitorService", "Received unsupported action=${intent.action}")
                    START_STICKY
                }
            }
        }.getOrElse { throwable ->
            AppLogger.error("MonitorService", "MonitorService failed to handle action=${intent?.action}", throwable)
            START_STICKY
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        AppLogger.warn("MonitorService", "Task removed; scheduling monitor restart if enabled")
        scheduleRestartIfNeeded()
    }

    override fun onDestroy() {
        super.onDestroy()
        AppLogger.warn("MonitorService", "onDestroy isStopping=$isStopping")
        if (!isStopping) {
            scheduleRestartIfNeeded()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun scheduleRestartIfNeeded() {
        if (!appContainer.settingsRepository.getSettings().monitoringEnabled) {
            return
        }
        val restartIntent = Intent(this, MonitorService::class.java).setAction(ACTION_START)
        val pendingIntent = PendingIntent.getService(
            this,
            100,
            restartIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + 2_000L
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        AppLogger.info("MonitorService", "Scheduled monitor restart at=$triggerAt")
    }

    private fun requestNotificationListenerRebind() {
        runCatching {
            NotificationListenerService.requestRebind(
                ComponentName(this, SmsNotificationListenerService::class.java),
            )
        }.onSuccess {
            AppLogger.info("MonitorService", "Requested notification listener rebind")
        }.onFailure { throwable ->
            AppLogger.warn("MonitorService", "Notification listener rebind request failed", throwable)
        }
    }

    private fun handleIncomingSms(intent: Intent) {
        val body = intent.getStringExtra(EXTRA_BODY).orEmpty()
        val sender = intent.getStringExtra(EXTRA_SENDER).orEmpty()
        val originPackage = intent.getStringExtra(EXTRA_ORIGIN_PACKAGE).orEmpty()
        SmsCandidateProcessor.process(
            context = this,
            sender = sender,
            body = body,
            receivedAt = intent.getLongExtra(EXTRA_RECEIVED_AT, System.currentTimeMillis()),
            originPackage = originPackage,
        )
    }

    companion object {
        const val ACTION_START = "com.smsguard.action.START_MONITORING"
        const val ACTION_STOP_MONITORING = "com.smsguard.action.STOP_MONITORING"
        const val ACTION_REFRESH = "com.smsguard.action.REFRESH_MONITORING"
        const val ACTION_SMS_MATCH = "com.smsguard.action.SMS_MATCH"

        const val EXTRA_SENDER = NotificationHelper.EXTRA_SENDER
        const val EXTRA_BODY = NotificationHelper.EXTRA_BODY
        const val EXTRA_RECEIVED_AT = NotificationHelper.EXTRA_RECEIVED_AT
        const val EXTRA_MATCHED_KEYWORD = NotificationHelper.EXTRA_MATCHED_KEYWORD
        const val EXTRA_ORIGIN_PACKAGE = "extra_origin_package"

        fun start(context: Context) {
            val intent = Intent(context, MonitorService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun refresh(context: Context) {
            val intent = Intent(context, MonitorService::class.java).setAction(ACTION_REFRESH)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MonitorService::class.java).setAction(ACTION_STOP_MONITORING)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { throwable ->
                AppLogger.warn("MonitorService", "Failed to request monitor stop through foreground service", throwable)
                context.applicationContext.stopService(Intent(context, MonitorService::class.java))
            }
        }
    }
}
