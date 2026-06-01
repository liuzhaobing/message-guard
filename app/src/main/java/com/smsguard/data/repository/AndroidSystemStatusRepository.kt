package com.smsguard.data.repository

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import com.smsguard.domain.model.SystemStatus
import com.smsguard.domain.repository.SystemStatusRepository

class AndroidSystemStatusRepository(
    private val context: Context,
) : SystemStatusRepository {
    override fun getSystemStatus(): SystemStatus {
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val powerManager = context.getSystemService(PowerManager::class.java)
        val notificationAccessGranted =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        val smsBroadcastGranted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        return SystemStatus(
            smsObservationGranted = smsBroadcastGranted,
            notificationsGranted = notificationsGranted(),
            notificationAccessGranted = notificationAccessGranted,
            dndAccessGranted = notificationManager.isNotificationPolicyAccessGranted,
            batteryOptimizationIgnored = powerManager.isIgnoringBatteryOptimizations(context.packageName),
            fullScreenIntentGranted = if (Build.VERSION.SDK_INT >= 34) {
                notificationManager.canUseFullScreenIntent()
            } else {
                true
            },
        )
    }

    private fun notificationsGranted(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()
}
