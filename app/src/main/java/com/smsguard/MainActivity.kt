package com.smsguard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.smsguard.app.appContainer
import com.smsguard.databinding.ActivityMainBinding
import com.smsguard.domain.model.DashboardData
import com.smsguard.domain.model.SystemStatus
import com.smsguard.domain.service.AlertFingerprint
import com.smsguard.domain.service.KeywordNormalizer
import com.smsguard.service.MonitorService
import com.smsguard.ui.MainViewModel
import com.smsguard.util.AutoStartSettingsNavigator
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val appContainer by lazy { appContainer() }
    private val viewModel: MainViewModel by viewModels { appContainer.mainViewModelFactory }
    private val timeFormatter by lazy { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }

    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refresh()
        refreshUi()
        if (granted) {
            Toast.makeText(this, R.string.sms_permission_granted, Toast.LENGTH_SHORT).show()
            if (viewModel.state.value.monitoringEnabled) {
                runCatching { MonitorService.start(this) }
            }
        } else {
            Toast.makeText(this, R.string.sms_permission_denied, Toast.LENGTH_LONG).show()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refresh()
        refreshUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.keywordsEditText.doAfterTextChanged {
            renderKeywordHelper(it?.toString().orEmpty())
        }

        binding.saveKeywordsButton.setOnClickListener {
            viewModel.saveKeywords(binding.keywordsEditText.text?.toString().orEmpty())
            MonitorService.refresh(this)
            Toast.makeText(this, R.string.save_success, Toast.LENGTH_SHORT).show()
        }

        binding.restoreKeywordsButton.setOnClickListener {
            val defaults = KeywordNormalizer.DEFAULT_KEYWORDS_RAW
            binding.keywordsEditText.setText(defaults)
            viewModel.saveKeywords(defaults)
            MonitorService.refresh(this)
            Toast.makeText(this, R.string.save_success, Toast.LENGTH_SHORT).show()
        }

        binding.requestPermissionsButton.setOnClickListener {
            requestSmsObservationAccess()
        }

        binding.openNotificationAccessButton.setOnClickListener {
            openNotificationListenerSettings()
        }

        binding.requestNotificationsButton.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                })
            }
        }

        binding.toggleMonitoringButton.setOnClickListener {
            if (!viewModel.state.value.systemStatus.smsObservationGranted) {
                Toast.makeText(this, R.string.permissions_missing, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val enable = !viewModel.state.value.monitoringEnabled
            viewModel.setMonitoringEnabled(enable)
            if (enable) {
                runCatching { MonitorService.start(this) }
                    .onSuccess {
                        Toast.makeText(this, R.string.monitoring_started, Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        Toast.makeText(this, R.string.monitoring_start_failed, Toast.LENGTH_SHORT).show()
                    }
            } else {
                MonitorService.stop(this)
                Toast.makeText(this, R.string.monitoring_stopped, Toast.LENGTH_SHORT).show()
            }
            refreshUi()
        }

        binding.openDndSettingsButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }

        binding.openBatterySettingsButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }

        binding.openFullScreenSettingsButton.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.parse("package:$packageName")
                })
            } else {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                })
            }
        }

        binding.primaryActionButton.setOnClickListener {
            performPrimaryAction(viewModel.state.value)
        }

        binding.clearRecentAlertsButton.setOnClickListener {
            appContainer.alertRepository.clearRecentAlerts()
            viewModel.refresh()
            Toast.makeText(this, R.string.recent_alerts_cleared, Toast.LENGTH_SHORT).show()
        }

        binding.openDebugLogsButton.setOnClickListener {
            startActivity(Intent(this, DebugLogActivity::class.java))
        }

        binding.openAutostartSettingsButton.setOnClickListener {
            val opened = AutoStartSettingsNavigator.open(this)
            if (!opened) {
                Toast.makeText(this, R.string.autostart_settings_fallback, Toast.LENGTH_SHORT).show()
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::bindDashboardData)
            }
        }

        if (viewModel.state.value.systemStatus.smsObservationGranted && viewModel.state.value.monitoringEnabled) {
            MonitorService.start(this)
        }

        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
        refreshUi()
    }

    private fun bindDashboardData(dashboardData: DashboardData) {
        val currentKeywords = binding.keywordsEditText.text?.toString().orEmpty()
        if (currentKeywords != dashboardData.rawKeywords && !binding.keywordsEditText.hasFocus()) {
            binding.keywordsEditText.setText(dashboardData.rawKeywords)
        }
        renderKeywordHelper(binding.keywordsEditText.text?.toString().orEmpty())

        binding.toggleMonitoringButton.text = if (dashboardData.monitoringEnabled) {
            getString(R.string.stop_monitoring)
        } else {
            getString(R.string.start_monitoring)
        }
        renderReadiness(dashboardData)
        renderRecentAlerts(dashboardData)
        renderSecondaryActions(dashboardData)

        binding.smsPermissionStatusText.text = buildStatusLine(
            getString(R.string.status_permissions),
            if (dashboardData.systemStatus.smsObservationGranted) getString(R.string.status_granted) else getString(R.string.status_missing),
        )
        binding.smsRoleStatusText.text = buildStatusLine(
            getString(R.string.status_notifications_access),
            if (dashboardData.systemStatus.notificationAccessGranted) getString(R.string.status_default) else getString(R.string.status_not_default),
        )
        binding.notificationStatusText.text = buildStatusLine(
            getString(R.string.status_notifications),
            if (dashboardData.systemStatus.notificationsGranted) getString(R.string.status_granted) else getString(R.string.status_missing),
        )
        binding.monitoringStatusText.text = buildStatusLine(
            getString(R.string.status_monitoring),
            if (dashboardData.monitoringEnabled) getString(R.string.status_enabled) else getString(R.string.status_disabled),
        )
        binding.dndStatusText.text = buildStatusLine(
            getString(R.string.status_dnd),
            if (dashboardData.systemStatus.dndAccessGranted) getString(R.string.status_granted) else getString(R.string.status_missing),
        )
        binding.batteryStatusText.text = buildStatusLine(
            getString(R.string.status_battery),
            if (dashboardData.systemStatus.batteryOptimizationIgnored) getString(R.string.status_ignored) else getString(R.string.status_optimized),
        )
        binding.fullScreenStatusText.text = buildStatusLine(
            getString(R.string.status_full_screen),
            if (dashboardData.systemStatus.fullScreenIntentGranted) getString(R.string.status_granted) else getString(R.string.status_missing),
        )
        binding.autostartStatusText.text = buildStatusLine(
            getString(R.string.status_autostart),
            getString(R.string.status_built_in),
        )
    }

    private fun refreshUi() {
        bindDashboardData(viewModel.state.value)
    }

    private fun renderKeywordHelper(rawKeywords: String) {
        val keywords = KeywordNormalizer.normalize(rawKeywords)
        binding.keywordsInputLayout.helperText = when {
            keywords.isEmpty() -> getString(R.string.keywords_helper_empty)
            keywords.any { it.length < 2 } -> getString(R.string.keywords_helper_short)
            else -> getString(R.string.keywords_helper_ready)
        }
    }

    private fun renderRecentAlerts(dashboardData: DashboardData) {
        binding.recentAlertsContainer.removeAllViews()
        val alerts = dashboardData.recentAlerts
        binding.recentAlertsEmptyText.isVisible = alerts.isEmpty()
        binding.recentAlertsContainer.isVisible = alerts.isNotEmpty()
        if (alerts.isEmpty()) {
            binding.recentAlertsEmptyText.text = getString(R.string.recent_alerts_empty)
            return
        }

        alerts.forEach { alert ->
            val itemView = LayoutInflater.from(this).inflate(
                R.layout.item_recent_alert,
                binding.recentAlertsContainer,
                false,
            )
            itemView.findViewById<android.widget.TextView>(R.id.alertTimeText).text =
                timeFormatter.format(Date(alert.triggeredAt))
            itemView.findViewById<android.widget.TextView>(R.id.alertSenderText).text =
                getString(
                    R.string.alert_history_sender,
                    alert.sender.ifBlank { getString(R.string.no_sender) },
                )
            itemView.findViewById<android.widget.TextView>(R.id.alertKeywordText).text =
                getString(R.string.alert_history_keyword, alert.matchedKeyword)
            itemView.findViewById<android.widget.TextView>(R.id.alertBodyText).text = alert.body
            binding.recentAlertsContainer.addView(itemView)
        }
    }

    private fun renderReadiness(dashboardData: DashboardData) {
        val missingActions = buildMissingActions(
            systemStatus = dashboardData.systemStatus,
            monitoringEnabled = dashboardData.monitoringEnabled,
        )
        val isReady = missingActions.isEmpty()
        binding.readinessBadgeText.text = if (isReady) {
            getString(R.string.readiness_ready)
        } else {
            getString(R.string.readiness_not_ready)
        }
        binding.readinessTitleText.text = getString(R.string.readiness_title)
        binding.readinessSummaryText.text = if (isReady) {
            getString(R.string.readiness_ready_summary)
        } else {
            getString(R.string.readiness_missing_summary, missingActions.size)
        }

        val primaryAction = missingActions.firstOrNull()?.first ?: PrimaryAction.RunSelfTest
        val nextActionText = missingActions.firstOrNull()?.second
            ?: getString(R.string.primary_action_run_self_test)
        binding.readinessNextActionText.isVisible = !isReady
        if (!isReady) {
            binding.readinessNextActionText.text = getString(
                R.string.next_action_value,
                getString(R.string.next_action_label),
                nextActionText,
            )
        } else {
            binding.readinessNextActionText.text = ""
        }
        binding.primaryActionButton.text = nextActionText
        binding.primaryActionButton.tag = primaryAction
    }

    private fun renderSecondaryActions(dashboardData: DashboardData) {
        val systemStatus = dashboardData.systemStatus
        binding.requestPermissionsButton.isVisible = !systemStatus.smsObservationGranted
        binding.openNotificationAccessButton.isVisible = !systemStatus.notificationAccessGranted
        binding.requestNotificationsButton.isVisible = !systemStatus.notificationsGranted
        binding.openFullScreenSettingsButton.isVisible = !systemStatus.fullScreenIntentGranted
        binding.openBatterySettingsButton.isVisible = true
        binding.openDndSettingsButton.isVisible = true
        binding.openAutostartSettingsButton.isVisible = true
        binding.toggleMonitoringButton.isVisible = true
        binding.secondaryActionsContainer.isVisible =
            binding.requestPermissionsButton.isVisible ||
                binding.openNotificationAccessButton.isVisible ||
                binding.requestNotificationsButton.isVisible ||
                binding.openFullScreenSettingsButton.isVisible ||
                binding.openBatterySettingsButton.isVisible ||
                binding.openDndSettingsButton.isVisible ||
                binding.openAutostartSettingsButton.isVisible ||
                binding.toggleMonitoringButton.isVisible
    }

    private fun buildMissingActions(
        systemStatus: SystemStatus,
        monitoringEnabled: Boolean,
    ): List<Pair<PrimaryAction, String>> =
        buildList {
            if (!systemStatus.smsObservationGranted) {
                add(PrimaryAction.RequestSmsPermissions to getString(R.string.primary_action_fix_permissions))
            }
            if (!systemStatus.notificationsGranted) {
                add(PrimaryAction.RequestNotifications to getString(R.string.primary_action_fix_notifications))
            }
            if (!monitoringEnabled && systemStatus.smsObservationGranted) {
                add(PrimaryAction.StartMonitoring to getString(R.string.primary_action_start_monitoring))
            }
        }

    private fun performPrimaryAction(dashboardData: DashboardData) {
        when (binding.primaryActionButton.tag as? PrimaryAction ?: PrimaryAction.RunSelfTest) {
            PrimaryAction.RequestSmsPermissions -> binding.requestPermissionsButton.performClick()
            PrimaryAction.RequestNotifications -> binding.requestNotificationsButton.performClick()
            PrimaryAction.OpenFullScreenSettings -> binding.openFullScreenSettingsButton.performClick()
            PrimaryAction.OpenBatterySettings -> binding.openBatterySettingsButton.performClick()
            PrimaryAction.StartMonitoring -> {
                if (!dashboardData.monitoringEnabled) {
                    binding.toggleMonitoringButton.performClick()
                }
            }
            PrimaryAction.RunSelfTest -> runSelfTest()
        }
    }

    private fun requestSmsObservationAccess() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, R.string.sms_permission_granted, Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, R.string.sms_access_default_required, Toast.LENGTH_LONG).show()
        smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
    }

    private fun openNotificationListenerSettings() {
        Toast.makeText(this, R.string.notification_listener_optional_hint, Toast.LENGTH_LONG).show()
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun runSelfTest() {
        val now = System.currentTimeMillis()
        val selfTestMessage = getString(R.string.self_test_message)
        val alert = com.smsguard.domain.model.AlertEvent(
            id = "self-test-$now",
            sender = getString(R.string.self_test_sender),
            body = selfTestMessage,
            matchedKeyword = getString(R.string.self_test_keyword),
            receivedAt = now,
            triggeredAt = now,
            fingerprint = AlertFingerprint.create(
                sender = getString(R.string.self_test_sender),
                body = "$selfTestMessage-$now",
            ),
        )
        val maxEntries = appContainer.settingsRepository.getSettings().maxHistoryEntries
        appContainer.alertRepository.recordAlert(alert, maxEntries)
        appContainer.alertRuntime.trigger(alert)
        viewModel.refresh()
        Toast.makeText(this, R.string.self_test_started, Toast.LENGTH_SHORT).show()
    }

    private fun buildStatusLine(label: String, value: String): String = "$label：$value"

    private enum class PrimaryAction {
        RequestSmsPermissions,
        RequestNotifications,
        OpenFullScreenSettings,
        OpenBatterySettings,
        StartMonitoring,
        RunSelfTest,
    }
}
