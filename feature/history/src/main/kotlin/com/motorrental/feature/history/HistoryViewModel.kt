package com.motorrental.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.motorrental.core.common.TimeProvider
import com.motorrental.domain.model.HistoryFilter
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.Rental
import com.motorrental.domain.usecase.ObserveHistoryUseCase
import com.motorrental.domain.usecase.ObserveMotorcyclesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import javax.inject.Inject

enum class HistoryDatePreset(val label: String) {
    ALL("Todo"),
    TODAY("Hoy"),
    LAST_7_DAYS("7 días"),
    THIS_MONTH("Este mes"),
    CUSTOM("Rango"),
}

data class HistoryUiState(
    val rentals: List<Rental> = emptyList(),
    val motorcycles: List<Motorcycle> = emptyList(),
    val filter: HistoryFilter = HistoryFilter(),
    val datePreset: HistoryDatePreset = HistoryDatePreset.ALL,
) {
    val totalRevenueCop: Long get() = rentals.sumOf { it.totalAmountCop }
    val totalExtraMinutes: Int get() = rentals.sumOf { it.extraMinutes }
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    observeHistoryUseCase: ObserveHistoryUseCase,
    observeMotorcyclesUseCase: ObserveMotorcyclesUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val filterFlow = MutableStateFlow(HistoryFilter())
    private val datePresetFlow = MutableStateFlow(HistoryDatePreset.ALL)

    val uiState: StateFlow<HistoryUiState> = combine(
        observeHistoryUseCase(filterFlow),
        observeMotorcyclesUseCase(includeInactive = true),
        filterFlow,
        datePresetFlow,
    ) { rentals, motos, filter, preset ->
        HistoryUiState(
            rentals = rentals,
            motorcycles = motos,
            filter = filter,
            datePreset = preset,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HistoryUiState(),
    )

    fun updateQuery(query: String) {
        filterFlow.update { it.copy(query = query) }
    }

    fun selectMotorcycle(motorcycleId: String?) {
        filterFlow.update { it.copy(motorcycleId = motorcycleId) }
    }

    fun selectDatePreset(preset: HistoryDatePreset) {
        val today = timeProvider.today()
        datePresetFlow.value = preset
        when (preset) {
            HistoryDatePreset.ALL -> filterFlow.update { it.copy(startDate = null, endDate = null) }
            HistoryDatePreset.TODAY -> filterFlow.update { it.copy(startDate = today, endDate = today) }
            HistoryDatePreset.LAST_7_DAYS -> filterFlow.update {
                it.copy(startDate = today.minusDays(6), endDate = today)
            }
            HistoryDatePreset.THIS_MONTH -> filterFlow.update {
                it.copy(startDate = today.withDayOfMonth(1), endDate = today)
            }
            HistoryDatePreset.CUSTOM -> Unit
        }
    }

    fun setCustomDateRange(start: LocalDate, end: LocalDate) {
        datePresetFlow.value = HistoryDatePreset.CUSTOM
        filterFlow.update { it.copy(startDate = start, endDate = end) }
    }

    fun clearFilters() {
        datePresetFlow.value = HistoryDatePreset.ALL
        filterFlow.value = HistoryFilter()
    }
}
