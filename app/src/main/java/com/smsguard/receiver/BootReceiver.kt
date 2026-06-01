package com.smsguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smsguard.app.appContainer
import com.smsguard.core.AppLogger
import com.smsguard.service.MonitorService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!context.appContainer().settingsRepository.getSettings().monitoringEnabled) {
            AppLogger.info("BootReceiver", "Ignored boot/package event because monitoring disabled action=${intent.action}")
            return
        }

        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            AppLogger.info("BootReceiver", "Starting MonitorService after action=${intent.action}")
            MonitorService.start(context)
        }
    }
}
