package com.motorrental.testing

import com.motorrental.core.common.AppError
import com.motorrental.core.common.AppLogger
import com.motorrental.core.common.AppResult
import com.motorrental.core.common.LogLevel
import com.motorrental.core.common.TimeProvider
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.PricingBreakdown
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.model.ThemeMode
import com.motorrental.domain.repository.MotorcycleRepository
import com.motorrental.domain.repository.RentalAlertScheduler
import com.motorrental.domain.repository.RentalRepository
import com.motorrental.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.Instant
import java.time.ZoneId

class FakeTimeProvider(
    initial: Instant = Instant.parse("2026-12-18T15:00:00Z"),
    private val zone: ZoneId = ZoneId.of("America/Bogota"),
) : TimeProvider {
    var current: Instant = initial
    override fun nowInstant(): Instant = current
    override fun zoneId(): ZoneId = zone
    fun advanceMinutes(minutes: Long) {
        current = current.plusSeconds(minutes * 60L)
    }
    fun advanceSeconds(seconds: Long) {
        current = current.plusSeconds(seconds)
    }
}

class FakeLogger : AppLogger {
    val logs = mutableListOf<Triple<LogLevel, String, String>>()
    override suspend fun log(level: LogLevel, tag: String, message: String, detail: String?) {
        logs += Triple(level, tag, message)
    }
}

class FakeAlertScheduler : RentalAlertScheduler {
    val scheduled = mutableMapOf<String, Instant>()
    val cancelled = mutableListOf<String>()
    override fun scheduleExpiryAlert(rentalId: String, motorcycleReference: String, plannedEndAt: Instant) {
        scheduled[rentalId] = plannedEndAt
    }
    override fun cancelExpiryAlert(rentalId: String) {
        scheduled.remove(rentalId)
        cancelled += rentalId
    }
}

class FakeSettingsRepository(
    initial: AppSettings = AppSettings(),
) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override fun observeSettings(): Flow<AppSettings> = state
    override suspend fun getSettings(): AppSettings = state.value
    override suspend fun updateThemeMode(themeMode: ThemeMode) = state.update { it.copy(themeMode = themeMode) }
    override suspend fun updateRoundingPolicy(policy: RoundingPolicy) = state.update { it.copy(roundingPolicy = policy) }
    override suspend fun updateGracePeriodMinutes(minutes: Int) = state.update { it.copy(gracePeriodMinutes = minutes) }
    override suspend fun updateNotificationsEnabled(enabled: Boolean) = state.update { it.copy(notificationsEnabled = enabled) }
    override suspend fun updateBusinessName(name: String) = state.update { it.copy(businessName = name) }
}

class InMemoryFleetAndRentalStore(
    initialMotorcycles: List<Motorcycle> = emptyList(),
    initialRentals: List<Rental> = emptyList(),
) : MotorcycleRepository, RentalRepository {
    private val motorcycles = MutableStateFlow(initialMotorcycles.associateBy { it.id })
    private val rentals = MutableStateFlow(initialRentals.associateBy { it.id })

    override fun observeActiveMotorcycles(): Flow<List<Motorcycle>> =
        motorcycles.map { map -> map.values.filter { it.isActive }.sortedBy { it.sortOrder } }

    override fun observeAllMotorcycles(): Flow<List<Motorcycle>> =
        motorcycles.map { map -> map.values.sortedBy { it.sortOrder } }

    override fun observeMotorcycleById(id: String): Flow<Motorcycle?> =
        motorcycles.map { it[id] }

    override suspend fun getMotorcycleById(id: String): Motorcycle? = motorcycles.value[id]

    override suspend fun insertMotorcycle(motorcycle: Motorcycle): AppResult<Unit> {
        motorcycles.update { it + (motorcycle.id to motorcycle) }
        return AppResult.Success(Unit)
    }

    override suspend fun insertMotorcycles(list: List<Motorcycle>): AppResult<Unit> {
        motorcycles.update { current -> current + list.associateBy { it.id } }
        return AppResult.Success(Unit)
    }

    override suspend fun updateMotorcycle(motorcycle: Motorcycle): AppResult<Unit> {
        if (!motorcycles.value.containsKey(motorcycle.id)) {
            return AppResult.Error(AppError.NotFound("Motocicleta no encontrada."))
        }
        motorcycles.update { it + (motorcycle.id to motorcycle) }
        return AppResult.Success(Unit)
    }

    override suspend fun updateStatusIfAllowed(
        id: String,
        newStatus: MotorcycleStatus,
        updatedAt: Instant,
    ): AppResult<Unit> {
        val active = rentals.value.values.firstOrNull { it.motorcycleId == id && !it.isFinished }
        if (active != null) return AppResult.Error(AppError.Conflict("Tiene alquiler activo."))
        val moto = motorcycles.value[id] ?: return AppResult.Error(AppError.NotFound("No encontrada."))
        motorcycles.update { it + (id to moto.copy(status = newStatus, updatedAt = updatedAt)) }
        return AppResult.Success(Unit)
    }

    override suspend fun deactivateMotorcycle(id: String, updatedAt: Instant): AppResult<Unit> {
        val active = rentals.value.values.firstOrNull { it.motorcycleId == id && !it.isFinished }
        if (active != null) return AppResult.Error(AppError.Conflict("Tiene alquiler activo."))
        val moto = motorcycles.value[id] ?: return AppResult.Error(AppError.NotFound("No encontrada."))
        motorcycles.update { it + (id to moto.copy(isActive = false, updatedAt = updatedAt)) }
        return AppResult.Success(Unit)
    }

    override fun observeActiveRentals(): Flow<List<Rental>> =
        rentals.map { map -> map.values.filter { !it.isFinished } }

    override fun observeCompletedRentals(): Flow<List<Rental>> =
        rentals.map { map -> map.values.filter { it.isFinished } }

    override fun observeAllRentals(): Flow<List<Rental>> =
        rentals.map { map -> map.values.toList() }

    override fun observeRentalById(id: String): Flow<Rental?> =
        rentals.map { it[id] }

    override fun observeRentalsForMotorcycle(motorcycleId: String): Flow<List<Rental>> =
        rentals.map { map -> map.values.filter { it.motorcycleId == motorcycleId } }

    override suspend fun getRentalById(id: String): Rental? = rentals.value[id]

    override suspend fun getActiveRentalForMotorcycle(motorcycleId: String): Rental? =
        rentals.value.values.firstOrNull { it.motorcycleId == motorcycleId && !it.isFinished }

    override suspend fun startRentalTransaction(
        rentalId: String,
        motorcycleId: String,
        startedAt: Instant,
        contractedMinutes: Int,
        plannedEndAt: Instant,
        initialAmountCop: Long,
    ): AppResult<Rental> {
        val moto = motorcycles.value[motorcycleId]
            ?: return AppResult.Error(AppError.NotFound("Motocicleta no existe."))
        if (moto.status != MotorcycleStatus.AVAILABLE) {
            return AppResult.Error(AppError.Conflict("Motocicleta no disponible."))
        }
        if (getActiveRentalForMotorcycle(motorcycleId) != null) {
            return AppResult.Error(AppError.Conflict("Alquiler duplicado."))
        }
        val rental = Rental(
            id = rentalId,
            motorcycleId = motorcycleId,
            motorcycleReferenceSnapshot = moto.reference,
            motorcycleColorNameSnapshot = moto.colorName,
            motorcycleColorHexSnapshot = moto.colorHex,
            startedAt = startedAt,
            contractedMinutes = contractedMinutes,
            plannedEndAt = plannedEndAt,
            initialAmountCop = initialAmountCop,
            totalAmountCop = initialAmountCop,
            status = RentalStatus.ACTIVE,
        )
        rentals.update { it + (rentalId to rental) }
        motorcycles.update { it + (motorcycleId to moto.copy(status = MotorcycleStatus.RENTED, updatedAt = startedAt)) }
        return AppResult.Success(rental)
    }

    override suspend fun startRentalGroupTransaction(
        groupId: String,
        motorcycleIds: List<String>,
        startedAt: Instant,
        contractedMinutes: Int,
        plannedEndAt: Instant,
        initialAmountCop: Long,
    ): AppResult<List<Rental>> {
        val selected = motorcycleIds.mapNotNull { motorcycles.value[it] }
        if (selected.size != motorcycleIds.size || selected.any { it.status != MotorcycleStatus.AVAILABLE }) {
            return AppResult.Error(AppError.Conflict("Hay motos no disponibles."))
        }
        val started = selected.map { moto ->
            Rental(
                id = java.util.UUID.randomUUID().toString(), motorcycleId = moto.id,
                motorcycleReferenceSnapshot = moto.reference, motorcycleColorNameSnapshot = moto.colorName,
                motorcycleColorHexSnapshot = moto.colorHex, startedAt = startedAt,
                contractedMinutes = contractedMinutes, plannedEndAt = plannedEndAt,
                initialAmountCop = initialAmountCop, totalAmountCop = initialAmountCop,
                groupId = groupId, status = RentalStatus.ACTIVE,
            )
        }
        rentals.update { current -> current + started.associateBy { it.id } }
        motorcycles.update { current -> current + selected.associate { it.id to it.copy(status = MotorcycleStatus.RENTED) } }
        return AppResult.Success(started)
    }

    override suspend fun confirmReturnTransaction(
        rentalId: String,
        returnedAt: Instant,
        pricing: PricingBreakdown,
    ): AppResult<Rental> {
        val rental = rentals.value[rentalId]
            ?: return AppResult.Error(AppError.NotFound("Alquiler no existe."))
        if (rental.isFinished) {
            return AppResult.Error(AppError.Conflict("Ya finalizado."))
        }
        val completed = rental.copy(
            returnedAt = returnedAt,
            extraMinutes = pricing.extraMinutes,
            additionalAmountCop = pricing.additionalAmountCop,
            totalAmountCop = pricing.totalAmountCop,
            roundingPolicyApplied = pricing.roundingPolicy,
            status = RentalStatus.COMPLETED,
        )
        rentals.update { it + (rentalId to completed) }
        val moto = motorcycles.value[rental.motorcycleId]
        if (moto != null) {
            motorcycles.update {
                it + (moto.id to moto.copy(status = MotorcycleStatus.AVAILABLE, updatedAt = returnedAt))
            }
        }
        return AppResult.Success(completed)
    }

    override suspend fun markOverdueRentals(now: Instant): Int {
        var count = 0
        rentals.update { current ->
            current.mapValues { (_, r) ->
                if (r.status == RentalStatus.ACTIVE && !now.isBefore(r.plannedEndAt)) {
                    count++
                    r.copy(status = RentalStatus.OVERDUE)
                } else {
                    r
                }
            }
        }
        return count
    }
}
