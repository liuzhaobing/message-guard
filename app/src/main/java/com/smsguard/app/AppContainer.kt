package com.smsguard.app

import android.content.Context
import com.smsguard.alert.AlertRuntime
import com.smsguard.data.codec.AlertEventJsonCodec
import com.smsguard.data.repository.AndroidSystemStatusRepository
import com.smsguard.data.repository.SharedPrefsAlertRepository
import com.smsguard.data.repository.SharedPrefsSettingsRepository
import com.smsguard.domain.repository.AlertRepository
import com.smsguard.domain.repository.SettingsRepository
import com.smsguard.domain.repository.SystemStatusRepository
import com.smsguard.domain.service.SmsKeywordMatcher
import com.smsguard.domain.usecase.LoadDashboardDataUseCase
import com.smsguard.domain.usecase.ProcessIncomingSmsUseCase
import com.smsguard.ui.MainViewModel

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settingsRepository: SettingsRepository = SharedPrefsSettingsRepository(appContext)
    val alertRepository: AlertRepository = SharedPrefsAlertRepository(appContext, AlertEventJsonCodec)
    val systemStatusRepository: SystemStatusRepository = AndroidSystemStatusRepository(appContext)
    val smsKeywordMatcher = SmsKeywordMatcher()

    val processIncomingSmsUseCase = ProcessIncomingSmsUseCase(
        settingsRepository = settingsRepository,
        alertRepository = alertRepository,
        smsKeywordMatcher = smsKeywordMatcher,
    )
    val loadDashboardDataUseCase = LoadDashboardDataUseCase(
        settingsRepository = settingsRepository,
        alertRepository = alertRepository,
        systemStatusRepository = systemStatusRepository,
    )

    val alertRuntime = AlertRuntime(
        context = appContext,
        alertRepository = alertRepository,
    )

    val mainViewModelFactory = MainViewModel.Factory(
        loadDashboardDataUseCase = loadDashboardDataUseCase,
        settingsRepository = settingsRepository,
    )
}
