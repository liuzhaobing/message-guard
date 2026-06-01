package com.smsguard

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.smsguard.core.AppLogger
import com.smsguard.app.appContainer
import com.smsguard.alert.NotificationHelper
import com.smsguard.domain.model.AlertEvent
import com.smsguard.databinding.ActivityAlarmBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAlarmBinding
    private val alertRuntime by lazy { appContainer().alertRuntime }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_SmsGuard_Alarm)
        super.onCreate(savedInstanceState)
        binding = ActivityAlarmBinding.inflate(layoutInflater)
        setContentView(binding.root)
        AppLogger.info("AlarmActivity", "onCreate called hasPayload=${intent.hasExtra(NotificationHelper.EXTRA_ID)}")

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    AppLogger.info("AlarmActivity", "Back press ignored while alert is active")
                }
            },
        )

        binding.stopAlertButton.setOnClickListener {
            alertRuntime.stop()
            finish()
        }

        renderPayload(resolvePayload())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AppLogger.info("AlarmActivity", "onNewIntent received hasPayload=${intent.hasExtra(NotificationHelper.EXTRA_ID)}")
        renderPayload(resolvePayload())
    }

    private fun resolvePayload(): AlertEvent? {
        val body = intent.getStringExtra(NotificationHelper.EXTRA_BODY)
        val sender = intent.getStringExtra(NotificationHelper.EXTRA_SENDER)
        val receivedAt = intent.getLongExtra(NotificationHelper.EXTRA_RECEIVED_AT, -1L)
        val keyword = intent.getStringExtra(NotificationHelper.EXTRA_MATCHED_KEYWORD)
        val id = intent.getStringExtra(NotificationHelper.EXTRA_ID)
        val triggeredAt = intent.getLongExtra(NotificationHelper.EXTRA_TRIGGERED_AT, -1L)
        val fingerprint = intent.getStringExtra(NotificationHelper.EXTRA_FINGERPRINT)

        return if (!id.isNullOrBlank() && !body.isNullOrBlank() && !keyword.isNullOrBlank() && receivedAt > 0L) {
            AlertEvent(
                id = id,
                sender = sender.orEmpty(),
                body = body,
                matchedKeyword = keyword,
                receivedAt = receivedAt,
                triggeredAt = triggeredAt.takeIf { it > 0L } ?: receivedAt,
                fingerprint = fingerprint.orEmpty(),
            )
        } else {
            alertRuntime.currentAlert()
        }
    }

    private fun renderPayload(payload: AlertEvent?) {
        payload?.fingerprint?.let(alertRuntime::markPresented)
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        binding.alarmSenderText.text = getString(
            R.string.alarm_sender_value,
            getString(R.string.alarm_sender_label),
            payload?.sender.orEmpty().ifBlank { getString(R.string.no_sender) },
        )
        binding.alarmTimeText.text = getString(
            R.string.alarm_time_value,
            getString(R.string.alarm_time_label),
            payload?.receivedAt?.takeIf { it > 0L }?.let { formatter.format(Date(it)) }.orEmpty(),
        )
        binding.alarmBodyText.text = getString(
            R.string.alarm_body_value,
            getString(R.string.alarm_body_label),
            payload?.body.orEmpty().ifBlank { getString(R.string.no_message) },
        )
    }
}
