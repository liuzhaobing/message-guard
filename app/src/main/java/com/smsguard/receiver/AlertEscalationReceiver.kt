package com.smsguard.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smsguard.app.appContainer
import com.smsguard.core.AppLogger

class AlertEscalationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val expectedFingerprint = intent.getStringExtra(EXTRA_FINGERPRINT).orEmpty()
        val attempt = intent.getIntExtra(EXTRA_ATTEMPT, 1)
        AppLogger.info(
            "AlertEscalationReceiver",
            "Received fallback escalation fingerprint=$expectedFingerprint attempt=$attempt",
        )
        context.appContainer().alertRuntime.rePresentIfActive(expectedFingerprint, attempt)
    }

    companion object {
        const val EXTRA_FINGERPRINT = "extra_fingerprint"
        const val EXTRA_ATTEMPT = "extra_attempt"
    }
}
