package com.motorrental.domain.repository

import com.motorrental.core.common.AppResult
import com.motorrental.domain.model.AppLogEntry
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.PricingBreakdown
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface MotorcycleRepository {
    fun observeActiveMotorcycles(): Flow<List<Motorcycle>>
    fun observeAllMotorcycles(): Flow<List<Motorcycle>>
    fun observeMotorcycleById(id: String): Flow<Motorcycle?>
    suspend fun getMotorcycleById(id: String): Motorcycle?
    suspend fun insertMotorcycle(motorcycle: Motorcycle): AppResult<Unit>
    suspend fun insertMotorcycles(motorcycles: List<Motorcycle>): AppResult<Unit>
    suspend fun updateMotorcycle(motorcycle: Motorcycle): AppResult<Unit>
    suspend fun updateStatusIfAllowed(id: String, newStatus: MotorcycleStatus, updatedAt: Instant): AppResult<Unit>
    suspend fun deactivateMotorcycle(id: String, updatedAt: Instant): AppResult<Unit>
}

interface RentalRepository {
    fun observeActiveRentals(): Flow<List<Rental>>
    fun observeCompletedRentals(): Flow<List<Rental>>
    fun observeAllRentals(): Flow<List<Rental>>
    fun observeRentalById(id: String): Flow<Rental?>
    fun observeRentalsForMotorcycle(motorcycleId: String): Flow<List<Rental>>
    suspend fun getRentalById(id: String): Rental?
    suspend fun getActiveRentalForMotorcycle(motorcycleId: String): Rental?

    /**
     * Atomically verifies the motorcycle is AVAILABLE with no active/overdue rental,
     * inserts the rental, and transitions the motorcycle to RENTED.
     */
    suspend fun startRentalTransaction(
        rentalId: String,
        motorcycleId: String,
        startedAt: Instant,
        contractedMinutes: Int,
        plannedEndAt: Instant,
        initialAmountCop: Long,
    ): AppResult<Rental>

    suspend fun startRentalGroupTransaction(
        groupId: String,
        motorcycleIds: List<String>,
        startedAt: Instant,
        contractedMinutes: Int,
        plannedEndAt: Instant,
        initialAmountCop: Long,
    ): AppResult<List<Rental>>

    /**
     * Atomically finalizes an ACTIVE/OVERDUE rental with the calculated return pricing
     * and transitions its motorcycle back to AVAILABLE.
     */
    suspend fun confirmReturnTransaction(
        rentalId: String,
        returnedAt: Instant,
        pricing: PricingBreakdown,
    ): AppResult<Rental>

    /**
     * Marks ACTIVE rentals whose plannedEndAt <= now as OVERDUE.
     * IMPORTANT: never modifies motorcycle status.
     */
    suspend fun markOverdueRentals(now: Instant): Int
}

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun getSettings(): AppSettings
    suspend fun updateThemeMode(themeMode: ThemeMode)
    suspend fun updateRoundingPolicy(policy: RoundingPolicy)
    suspend fun updateGracePeriodMinutes(minutes: Int)
    suspend fun updateNotificationsEnabled(enabled: Boolean)
    suspend fun updateBusinessName(name: String)
}

interface AppLogRepository {
    fun observeRecentLogs(limit: Int = 100): Flow<List<AppLogEntry>>
    suspend fun clearLogs()
}

interface RentalAlertScheduler {
    fun scheduleExpiryAlert(rentalId: String, motorcycleReference: String, plannedEndAt: Instant)
    fun cancelExpiryAlert(rentalId: String)
}
