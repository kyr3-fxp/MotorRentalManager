package com.motorrental.domain.usecase

import com.motorrental.core.common.TimeProvider
import com.motorrental.core.security.InputValidator
import com.motorrental.domain.model.AppLogEntry
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.DailyRevenuePoint
import com.motorrental.domain.model.DashboardSnapshot
import com.motorrental.domain.model.HistoryFilter
import com.motorrental.domain.model.MotorcycleDashboardItem
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.MotorcycleUsageStat
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import com.motorrental.domain.model.ReportPeriod
import com.motorrental.domain.model.ReportStats
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.model.ThemeMode
import com.motorrental.domain.repository.AppLogRepository
import com.motorrental.domain.repository.MotorcycleRepository
import com.motorrental.domain.repository.RentalRepository
import com.motorrental.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

class ObserveDashboardUseCase @Inject constructor(
    private val motorcycleRepository: MotorcycleRepository,
    private val rentalRepository: RentalRepository,
    private val timeProvider: TimeProvider,
) {
    operator fun invoke(tickFlow: Flow<Instant>): Flow<DashboardSnapshot> = combine(
        motorcycleRepository.observeActiveMotorcycles(),
        rentalRepository.observeAllRentals(),
        tickFlow,
    ) { motorcycles, rentals, now ->
        val zone = timeProvider.zoneId()
        val today = now.atZone(zone).toLocalDate()
        val activeByMoto = rentals
            .filter { !it.isFinished }
            .associateBy { it.motorcycleId }

        val items = motorcycles.map { moto ->
            MotorcycleDashboardItem(
                motorcycle = moto,
                activeRental = activeByMoto[moto.id],
            )
        }

        val overdueCount = activeByMoto.values.count { it.effectiveStatus(now) == RentalStatus.OVERDUE }
        val completedToday = rentals.filter { rental ->
            rental.status == RentalStatus.COMPLETED &&
                rental.returnedAt?.atZone(zone)?.toLocalDate() == today
        }
        val startedTodayCount = rentals.count { rental ->
            rental.startedAt.atZone(zone).toLocalDate() == today
        }

        DashboardSnapshot(
            items = items,
            totalMotorcycles = motorcycles.size,
            availableCount = motorcycles.count { it.status == MotorcycleStatus.AVAILABLE },
            rentedCount = motorcycles.count { it.status == MotorcycleStatus.RENTED },
            maintenanceCount = motorcycles.count { it.status == MotorcycleStatus.MAINTENANCE },
            outOfServiceCount = motorcycles.count { it.status == MotorcycleStatus.OUT_OF_SERVICE },
            overdueCount = overdueCount,
            todayCompletedRevenueCop = completedToday.sumOf { it.totalAmountCop },
            todayCompletedRentalsCount = completedToday.size,
            todayStartedRentalsCount = startedTodayCount,
        )
    }
}

class ObserveHistoryUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
    private val timeProvider: TimeProvider,
) {
    operator fun invoke(filterFlow: Flow<HistoryFilter>): Flow<List<Rental>> = combine(
        rentalRepository.observeCompletedRentals(),
        filterFlow,
    ) { completed, filter ->
        val zone = timeProvider.zoneId()
        val normalizedQuery = filter.query.trim().lowercase()
        completed.filter { rental ->
            val date = (rental.returnedAt ?: rental.startedAt).atZone(zone).toLocalDate()
            val matchesStart = filter.startDate == null || !date.isBefore(filter.startDate)
            val matchesEnd = filter.endDate == null || !date.isAfter(filter.endDate)
            val matchesMoto = filter.motorcycleId == null || rental.motorcycleId == filter.motorcycleId
            val matchesQuery = normalizedQuery.isBlank() ||
                rental.motorcycleReferenceSnapshot.lowercase().contains(normalizedQuery) ||
                rental.motorcycleColorNameSnapshot.lowercase().contains(normalizedQuery) ||
                rental.id.lowercase().contains(normalizedQuery)
            matchesStart && matchesEnd && matchesMoto && matchesQuery
        }
    }
}

class ObserveReportsUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
    private val motorcycleRepository: MotorcycleRepository,
    private val timeProvider: TimeProvider,
) {
    data class ReportQuery(
        val period: ReportPeriod = ReportPeriod.WEEK,
        val customStartDate: LocalDate? = null,
        val customEndDate: LocalDate? = null,
    )

    operator fun invoke(queryFlow: Flow<ReportQuery>): Flow<ReportStats> = combine(
        rentalRepository.observeAllRentals(),
        motorcycleRepository.observeActiveMotorcycles(),
        queryFlow,
    ) { allRentals, motorcycles, query ->
        val zone = timeProvider.zoneId()
        val now = timeProvider.nowInstant()
        val today = now.atZone(zone).toLocalDate()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val monthStart = today.withDayOfMonth(1)

        val completed = allRentals.filter { it.status == RentalStatus.COMPLETED }
        val active = allRentals.filter { !it.isFinished }

        fun rentalDate(rental: Rental): LocalDate =
            (rental.returnedAt ?: rental.startedAt).atZone(zone).toLocalDate()

        val dayRevenue = completed.filter { rentalDate(it) == today }.sumOf { it.totalAmountCop }
        val weekRevenue = completed.filter { !rentalDate(it).isBefore(weekStart) }.sumOf { it.totalAmountCop }
        val monthRevenue = completed.filter { !rentalDate(it).isBefore(monthStart) }.sumOf { it.totalAmountCop }

        val (startDate, endDate) = when (query.period) {
            ReportPeriod.TODAY -> today to today
            ReportPeriod.WEEK -> weekStart to today
            ReportPeriod.MONTH -> monthStart to today
            ReportPeriod.CUSTOM -> {
                val start = query.customStartDate ?: weekStart
                val end = query.customEndDate ?: today
                if (end.isBefore(start)) end to start else start to end
            }
        }

        val periodCompleted = completed.filter { r ->
            val d = rentalDate(r)
            !d.isBefore(startDate) && !d.isAfter(endDate)
        }

        val periodRevenue = periodCompleted.sumOf { it.totalAmountCop }
        val periodAdditional = periodCompleted.sumOf { it.additionalAmountCop }
        val totalContracted = periodCompleted.sumOf { it.contractedMinutes }
        val totalExtra = periodCompleted.sumOf { it.extraMinutes }
        val totalMinutes = totalContracted + totalExtra
        val averageTicket = if (periodCompleted.isEmpty()) 0L else periodRevenue / periodCompleted.size
        val averageDuration = if (periodCompleted.isEmpty()) 0 else totalMinutes / periodCompleted.size

        val groupedByDate = periodCompleted.groupBy(::rentalDate)
        val series = buildDailySeries(startDate, endDate, groupedByDate)

        val usageByMoto = periodCompleted
            .groupBy { it.motorcycleId }
            .map { (motoId, list) ->
                val sample = list.first()
                val motoMinutes = list.sumOf { it.contractedMinutes + it.extraMinutes }
                val motoRevenue = list.sumOf { it.totalAmountCop }
                MotorcycleUsageStat(
                    motorcycleId = motoId,
                    reference = sample.motorcycleReferenceSnapshot,
                    colorName = sample.motorcycleColorNameSnapshot,
                    colorHex = sample.motorcycleColorHexSnapshot,
                    rentalsCount = list.size,
                    totalMinutes = motoMinutes,
                    totalRevenueCop = motoRevenue,
                    shareFraction = if (periodRevenue > 0L) {
                        motoRevenue.toFloat() / periodRevenue.toFloat()
                    } else if (periodCompleted.isNotEmpty()) {
                        list.size.toFloat() / periodCompleted.size.toFloat()
                    } else {
                        0f
                    },
                )
            }
            .sortedWith(compareByDescending<MotorcycleUsageStat> { it.rentalsCount }.thenByDescending { it.totalRevenueCop })

        val fleetCounts = MotorcycleStatus.entries.associateWith { status ->
            motorcycles.count { it.status == status }
        }

        ReportStats(
            period = query.period,
            startDate = startDate,
            endDate = endDate,
            dayRevenueCop = dayRevenue,
            weekRevenueCop = weekRevenue,
            monthRevenueCop = monthRevenue,
            periodRevenueCop = periodRevenue,
            periodAdditionalRevenueCop = periodAdditional,
            periodRentalsCount = periodCompleted.size,
            totalContractedMinutes = totalContracted,
            totalExtraMinutes = totalExtra,
            totalRentedMinutes = totalMinutes,
            averageTicketCop = averageTicket,
            averageDurationMinutes = averageDuration,
            activeRentalsCount = active.size,
            overdueRentalsCount = active.count { it.effectiveStatus(now) == RentalStatus.OVERDUE },
            fleetStatusCounts = fleetCounts,
            dailySeries = series,
            topMotorcycles = usageByMoto,
        )
    }

    private fun buildDailySeries(
        startDate: LocalDate,
        endDate: LocalDate,
        grouped: Map<LocalDate, List<Rental>>,
    ): List<DailyRevenuePoint> {
        val result = mutableListOf<DailyRevenuePoint>()
        var current = startDate
        var guard = 0
        while (!current.isAfter(endDate) && guard < 366) {
            val dayRentals = grouped[current].orEmpty()
            result.add(
                DailyRevenuePoint(
                    date = current,
                    revenueCop = dayRentals.sumOf { it.totalAmountCop },
                    rentalsCount = dayRentals.size,
                ),
            )
            current = current.plusDays(1)
            guard++
        }
        return result
    }
}

class ObserveSettingsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    operator fun invoke(): Flow<AppSettings> = settingsRepository.observeSettings()
}

class UpdateSettingsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    suspend fun updateThemeMode(themeMode: ThemeMode) = settingsRepository.updateThemeMode(themeMode)
    suspend fun updateRoundingPolicy(policy: RoundingPolicy) = settingsRepository.updateRoundingPolicy(policy)
    suspend fun updateGracePeriodMinutes(minutes: Int) =
        settingsRepository.updateGracePeriodMinutes(minutes.coerceIn(0, 5))
    suspend fun updateNotificationsEnabled(enabled: Boolean) =
        settingsRepository.updateNotificationsEnabled(enabled)
    suspend fun updateBusinessName(name: String) =
        settingsRepository.updateBusinessName(InputValidator.sanitizeBusinessName(name))
}

class ObserveLogsUseCase @Inject constructor(
    private val appLogRepository: AppLogRepository,
) {
    operator fun invoke(limit: Int = 100): Flow<List<AppLogEntry>> =
        appLogRepository.observeRecentLogs(limit)

    suspend fun clear() = appLogRepository.clearLogs()
}

@Suppress("unused")
private fun Instant.toLocalDate(zone: ZoneId): LocalDate = atZone(zone).toLocalDate()
