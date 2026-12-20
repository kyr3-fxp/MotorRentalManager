package com.motorrental.domain.model

import java.time.Instant
import java.time.LocalDate

enum class MotorcycleStatus {
    AVAILABLE,
    RENTED,
    MAINTENANCE,
    OUT_OF_SERVICE,
}

enum class RentalStatus {
    ACTIVE,
    OVERDUE,
    COMPLETED,
}

enum class RoundingPolicy {
    /** Any positive fraction of an extra minute counts as a full additional minute. */
    CEIL_MINUTE,
    /** Only fully completed additional minutes are charged. */
    FLOOR_MINUTE,
    /** 30 seconds or more rounds up to the next additional minute. */
    HALF_UP_MINUTE,
    /** Applies a configurable grace period before rounding remaining positive time up. */
    GRACE_PERIOD_THEN_CEIL,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class Motorcycle(
    val id: String,
    val reference: String,
    val colorName: String,
    val colorHex: Long,
    val brand: String? = null,
    val model: String? = null,
    val plate: String? = null,
    val imageUri: String? = null,
    val status: MotorcycleStatus = MotorcycleStatus.AVAILABLE,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Instant,
    val updatedAt: Instant,
)

data class Rental(
    val id: String,
    val motorcycleId: String,
    val motorcycleReferenceSnapshot: String,
    val motorcycleColorNameSnapshot: String,
    val motorcycleColorHexSnapshot: Long,
    val startedAt: Instant,
    val contractedMinutes: Int,
    val plannedEndAt: Instant,
    val returnedAt: Instant? = null,
    val extraMinutes: Int = 0,
    val initialAmountCop: Long,
    val additionalAmountCop: Long = 0L,
    val totalAmountCop: Long,
    val roundingPolicyApplied: RoundingPolicy? = null,
    val surchargeCollected: Boolean = true,
    val groupId: String? = null,
    val status: RentalStatus,
) {
    val isFinished: Boolean get() = status == RentalStatus.COMPLETED

    fun effectiveStatus(now: Instant): RentalStatus = when {
        status == RentalStatus.COMPLETED -> RentalStatus.COMPLETED
        !now.isBefore(plannedEndAt) -> RentalStatus.OVERDUE
        else -> RentalStatus.ACTIVE
    }

    fun remainingMillis(now: Instant): Long =
        plannedEndAt.toEpochMilli() - now.toEpochMilli()
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val roundingPolicy: RoundingPolicy = RoundingPolicy.CEIL_MINUTE,
    val gracePeriodMinutes: Int = 0,
    val notificationsEnabled: Boolean = true,
    val businessName: String = "Motor Rental Manager",
)

data class AppLogEntry(
    val id: Long = 0L,
    val timestamp: Instant,
    val level: String,
    val tag: String,
    val message: String,
    val detail: String? = null,
)

data class PricingBreakdown(
    val contractedMinutes: Int,
    val initialAmountCop: Long,
    val extraMinutes: Int,
    val additionalAmountCop: Long,
    val totalAmountCop: Long,
    val roundingPolicy: RoundingPolicy,
    val gracePeriodMinutes: Int,
)

data class ReturnSummary(
    val rental: Rental,
    val returnedAt: Instant,
    val overdueMillis: Long,
    val pricing: PricingBreakdown,
)

data class MotorcycleDashboardItem(
    val motorcycle: Motorcycle,
    val activeRental: Rental? = null,
)

data class DashboardSnapshot(
    val items: List<MotorcycleDashboardItem>,
    val totalMotorcycles: Int,
    val availableCount: Int,
    val rentedCount: Int,
    val maintenanceCount: Int,
    val outOfServiceCount: Int,
    val overdueCount: Int,
    val todayCompletedRevenueCop: Long,
    val todayCompletedRentalsCount: Int,
    val todayStartedRentalsCount: Int,
)

data class HistoryFilter(
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val motorcycleId: String? = null,
    val query: String = "",
)

enum class ReportPeriod {
    TODAY,
    WEEK,
    MONTH,
    CUSTOM,
}

data class DailyRevenuePoint(
    val date: LocalDate,
    val revenueCop: Long,
    val rentalsCount: Int,
)

data class MotorcycleUsageStat(
    val motorcycleId: String,
    val reference: String,
    val colorName: String,
    val colorHex: Long,
    val rentalsCount: Int,
    val totalMinutes: Int,
    val totalRevenueCop: Long,
    val shareFraction: Float,
)

data class ReportStats(
    val period: ReportPeriod,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val dayRevenueCop: Long,
    val weekRevenueCop: Long,
    val monthRevenueCop: Long,
    val periodRevenueCop: Long,
    val periodAdditionalRevenueCop: Long,
    val periodRentalsCount: Int,
    val totalContractedMinutes: Int,
    val totalExtraMinutes: Int,
    val totalRentedMinutes: Int,
    val averageTicketCop: Long,
    val averageDurationMinutes: Int,
    val activeRentalsCount: Int,
    val overdueRentalsCount: Int,
    val fleetStatusCounts: Map<MotorcycleStatus, Int>,
    val dailySeries: List<DailyRevenuePoint>,
    val topMotorcycles: List<MotorcycleUsageStat>,
)
