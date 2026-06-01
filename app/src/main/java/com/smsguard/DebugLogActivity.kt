package com.smsguard

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.smsguard.core.AppLogger
import com.smsguard.databinding.ActivityDebugLogBinding

class DebugLogActivity : AppCompatActivity() {
    private lateinit var binding: ActivityDebugLogBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDebugLogBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.refreshLogsButton.setOnClickListener { renderLogs() }
        binding.clearLogsButton.setOnClickListener {
            AppLogger.clear()
            renderLogs()
        }
        binding.copyLogsButton.setOnClickListener {
            val clipboardManager = getSystemService(ClipboardManager::class.java)
            val logs = AppLogger.snapshot().ifBlank { getString(R.string.debug_logs_empty) }
            clipboardManager.setPrimaryClip(ClipData.newPlainText("sms-guard-logs", logs))
            Toast.makeText(this, R.string.logs_copied, Toast.LENGTH_SHORT).show()
        }

        renderLogs()
    }

    private fun renderLogs() {
        binding.logsText.text = AppLogger.snapshot().ifBlank { getString(R.string.debug_logs_empty) }
    }
}
