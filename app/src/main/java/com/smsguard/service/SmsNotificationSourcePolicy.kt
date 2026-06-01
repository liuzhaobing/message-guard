package com.smsguard.service

object SmsNotificationSourcePolicy {
    private val knownSmsPackages = setOf(
        "com.android.mms",
        "com.android.messaging",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.miui.mms",
        "com.huawei.message",
        "com.hihonor.message",
        "com.coloros.mms",
        "com.oplus.mms",
        "com.bbk.messaging",
        "com.vivo.messaging",
        "com.meizu.mms",
        "com.sonyericsson.conversations",
        "com.motorola.messaging",
    )

    fun isRecognizedSmsSource(
        packageName: String,
        defaultSmsPackage: String?,
    ): Boolean {
        val normalizedPackage = packageName.trim()
        if (normalizedPackage.isBlank()) {
            return false
        }
        if (normalizedPackage == defaultSmsPackage?.trim()) {
            return true
        }
        return normalizedPackage in knownSmsPackages
    }
}
