package com.motorrental.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.motorrental.core.common.TimeProvider
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.DashboardSnapshot
import com.motorrental.domain.model.MotorcycleDashboardItem
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import com.motorrental.domain.usecase.CalculateRentalPriceUseCase
import com.motorrental.domain.usecase.ObserveDashboardUseCase
import com.motorrental.domain.usecase.ObserveSettingsUseCase
import com.motorrental.domain.usecase.SyncOverdueRentalsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

enum class DashboardFilter(val label: String) {
    ALL("Todas"),
    AVAILABLE("Disponibles"),
    RENTED("Alquiladas"),
    OVERDUE("Vencidas"),
    MAINTENANCE("Taller"),
}

data class DashboardUiState(
    val isLoading: Boolean = true,
    val now: Instant = Instant.now(),
    val settings: AppSettings = AppSettings(),
    val snapshot: DashboardSnapshot = DashboardSnapshot(
        items = emptyList(),
        totalMotorcycles = 0,
        availableCount = 0,
        rentedCount = 0,
        maintenanceCount = 0,
        outOfServiceCount = 0,
        overdueCount = 0,
        todayCompletedRevenueCop = 0L,
        todayCompletedRentalsCount = 0,
        todayStartedRentalsCount = 0,
    ),
    val selectedFilter: DashboardFilter = DashboardFilter.ALL,
) {
    val filteredItems: List<MotorcycleDashboardItem>
        get() = when (selectedFilter) {
            DashboardFilter.ALL -> snapshot.items
            DashboardFilter.AVAILABLE -> snapshot.items.filter { it.motorcycle.status == MotorcycleStatus.AVAILABLE }
            DashboardFilter.RENTED -> snapshot.items.filter { it.motorcycle.status == MotorcycleStatus.RENTED }
            DashboardFilter.OVERDUE -> snapshot.items.filter {
                it.activeRental?.effectiveStatus(now) == RentalStatus.OVERDUE
            }
            DashboardFilter.MAINTENANCE -> snapshot.items.filter {
                it.motorcycle.status == MotorcycleStatus.MAINTENANCE ||
                    it.motorcycle.status == MotorcycleStatus.OUT_OF_SERVICE
            }
        }
}

@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeDashboardUseCase: ObserveDashboardUseCase,
    observeSettingsUseCase: ObserveSettingsUseCase,
    private val calculateRentalPriceUseCase: CalculateRentalPriceUseCase,
    private val syncOverdueRentalsUseCase: SyncOverdueRentalsUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(DashboardFilter.ALL)

    private val tickerFlow: Flow<Instant> = flow {
        while (true) {
            val now = timeProvider.nowInstant()
            emit(now)
            delay(1_000L)
        }
    }

    private var lastSyncedOverdueCount = -1

    val uiState: StateFlow<DashboardUiState> = combine(
        observeDashboardUseCase(tickerFlow),
        observeSettingsUseCase(),
        selectedFilter,
    ) { snapshot, settings, filter ->
        val now = timeProvider.nowInstant()
        if (snapshot.overdueCount > 0 && snapshot.overdueCount != lastSyncedOverdueCount) {
            lastSyncedOverdueCount = snapshot.overdueCount
            viewModelScope.launch {
                syncOverdueRentalsUseCase(now)
            }
        } else if (snapshot.overdueCount == 0) {
            lastSyncedOverdueCount = 0
        }
        DashboardUiState(
            isLoading = false,
            now = now,
            settings = settings,
            snapshot = snapshot,
            selectedFilter = filter,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState(now = timeProvider.nowInstant()),
    )

    fun selectFilter(filter: DashboardFilter) {
        selectedFilter.value = filter
    }

    fun calculateLiveEstimatedTotalCop(rental: Rental, now: Instant, settings: AppSettings): Long =
        calculateRentalPriceUseCase.calculateLiveBreakdown(
            rental = rental,
            now = now,
            policy = settings.roundingPolicy,
            gracePeriodMinutes = settings.gracePeriodMinutes,
        ).totalAmountCop
}
