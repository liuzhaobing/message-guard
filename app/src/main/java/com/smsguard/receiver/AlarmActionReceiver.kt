package com.smsguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smsguard.app.appContainer
import com.smsguard.alert.NotificationHelper
import com.smsguard.core.AppLogger
import com.smsguard.service.MonitorService

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_STOP_ALERT -> {
                AppLogger.info("AlarmActionReceiver", "Received stop alert action")
                context.appContainer().alertRuntime.stop()
            }

            ACTION_STOP_MONITORING -> {
                AppLogger.info("AlarmActionReceiver", "Received stop monitoring action")
                context.appContainer().settingsRepository.setMonitoringEnabled(false)
                context.appContainer().alertRuntime.stop()
                NotificationHelper.cancelMonitoringNotification(context)
                context.stopService(Intent(context, MonitorService::class.java))
            }
        }
    }

    companion object {
        const val ACTION_STOP_ALERT = "com.smsguard.action.STOP_ALERT"
        const val ACTION_STOP_MONITORING = "com.smsguard.action.STOP_MONITORING"
    }
}
