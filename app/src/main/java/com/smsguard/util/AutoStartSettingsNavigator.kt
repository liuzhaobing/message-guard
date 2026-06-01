package com.smsguard.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

object AutoStartSettingsNavigator {
    fun open(context: Context): Boolean {
        val intents = buildIntents()
        val vendorIntent = intents.firstOrNull()
        if (vendorIntent != null && vendorIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(vendorIntent)
            return true
        }

        val fallbackIntent = appDetailsIntent(context)
        context.startActivity(fallbackIntent)
        return false
    }

    private fun buildIntents(): List<Intent> {
        val brand = Build.BRAND.lowercase()
        val manufacturer = Build.MANUFACTURER.lowercase()

        val vendorIntent = when {
            brand.contains("xiaomi") || manufacturer.contains("xiaomi") -> Intent().apply {
                component = ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity",
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            brand.contains("oppo") || manufacturer.contains("oppo") -> Intent().apply {
                component = ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            brand.contains("vivo") || manufacturer.contains("vivo") -> Intent().apply {
                component = ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            brand.contains("huawei") || manufacturer.contains("huawei") || brand.contains("honor") -> Intent().apply {
                component = ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            else -> null
        }

        return listOfNotNull(vendorIntent)
    }

    private fun appDetailsIntent(context: Context): Intent {
        val packageName = context.packageName
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
