package com.smsguard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.smsguard.domain.model.DashboardData
import com.smsguard.domain.repository.SettingsRepository
import com.smsguard.domain.usecase.LoadDashboardDataUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel(
    private val loadDashboardDataUseCase: LoadDashboardDataUseCase,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(loadDashboardDataUseCase.execute())
    val state: StateFlow<DashboardData> = mutableState.asStateFlow()

    fun refresh() {
        mutableState.value = loadDashboardDataUseCase.execute()
    }

    fun saveKeywords(rawKeywords: String) {
        settingsRepository.saveKeywords(rawKeywords)
        refresh()
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        settingsRepository.setMonitoringEnabled(enabled)
        refresh()
    }

    class Factory(
        private val loadDashboardDataUseCase: LoadDashboardDataUseCase,
        private val settingsRepository: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MainViewModel(
                loadDashboardDataUseCase = loadDashboardDataUseCase,
                settingsRepository = settingsRepository,
            ) as T
    }
}
