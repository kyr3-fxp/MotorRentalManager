package com.motorrental.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.motorrental.domain.model.AppLogEntry
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.model.ThemeMode
import com.motorrental.domain.usecase.ObserveLogsUseCase
import com.motorrental.domain.usecase.ObserveSettingsUseCase
import com.motorrental.domain.usecase.UpdateSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val logs: List<AppLogEntry> = emptyList(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeSettingsUseCase: ObserveSettingsUseCase,
    private val updateSettingsUseCase: UpdateSettingsUseCase,
    private val observeLogsUseCase: ObserveLogsUseCase,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        observeSettingsUseCase(),
        observeLogsUseCase(limit = 50),
    ) { settings, logs ->
        SettingsUiState(settings = settings, logs = logs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { updateSettingsUseCase.updateThemeMode(mode) }
    }

    fun setRoundingPolicy(policy: RoundingPolicy) {
        viewModelScope.launch { updateSettingsUseCase.updateRoundingPolicy(policy) }
    }

    fun setGracePeriod(minutes: Int) {
        viewModelScope.launch { updateSettingsUseCase.updateGracePeriodMinutes(minutes) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { updateSettingsUseCase.updateNotificationsEnabled(enabled) }
    }

    fun setBusinessName(name: String) {
        viewModelScope.launch { updateSettingsUseCase.updateBusinessName(name) }
    }

    fun clearLogs() {
        viewModelScope.launch { observeLogsUseCase.clear() }
    }
}
