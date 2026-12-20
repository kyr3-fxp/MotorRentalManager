package com.motorrental.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.motorrental.core.common.TimeProvider
import com.motorrental.domain.model.ReportPeriod
import com.motorrental.domain.model.ReportStats
import com.motorrental.domain.model.Rental
import com.motorrental.domain.usecase.ObserveAllRentalsUseCase
import com.motorrental.domain.usecase.ObserveReportsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ReportsViewModel @Inject constructor(
    observeReportsUseCase: ObserveReportsUseCase,
    observeAllRentalsUseCase: ObserveAllRentalsUseCase,
    timeProvider: TimeProvider,
) : ViewModel() {

    val allRentals: StateFlow<List<Rental>> = observeAllRentalsUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val queryFlow = MutableStateFlow(ObserveReportsUseCase.ReportQuery(period = ReportPeriod.WEEK))

    val uiState: StateFlow<ReportStats> = observeReportsUseCase(queryFlow)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ReportStats(
                period = ReportPeriod.WEEK,
                startDate = timeProvider.today().minusDays(6),
                endDate = timeProvider.today(),
                dayRevenueCop = 0L,
                weekRevenueCop = 0L,
                monthRevenueCop = 0L,
                periodRevenueCop = 0L,
                periodAdditionalRevenueCop = 0L,
                periodRentalsCount = 0,
                totalContractedMinutes = 0,
                totalExtraMinutes = 0,
                totalRentedMinutes = 0,
                averageTicketCop = 0L,
                averageDurationMinutes = 0,
                activeRentalsCount = 0,
                overdueRentalsCount = 0,
                fleetStatusCounts = emptyMap(),
                dailySeries = emptyList(),
                topMotorcycles = emptyList(),
            ),
        )

    fun selectPeriod(period: ReportPeriod) {
        queryFlow.value = ObserveReportsUseCase.ReportQuery(period = period)
    }

    fun setCustomRange(start: LocalDate, end: LocalDate) {
        queryFlow.value = ObserveReportsUseCase.ReportQuery(
            period = ReportPeriod.CUSTOM,
            customStartDate = start,
            customEndDate = end,
        )
    }
}
