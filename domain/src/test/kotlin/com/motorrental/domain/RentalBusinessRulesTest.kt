package com.motorrental.domain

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
import com.motorrental.domain.pricing.RentalPricingCalculator
import com.motorrental.domain.repository.MotorcycleRepository
import com.motorrental.domain.repository.RentalAlertScheduler
import com.motorrental.domain.repository.RentalRepository
import com.motorrental.domain.repository.SettingsRepository
import com.motorrental.domain.usecase.ChangeMotorcycleStatusUseCase
import com.motorrental.domain.usecase.ConfirmReturnUseCase
import com.motorrental.domain.usecase.ObserveDashboardUseCase
import com.motorrental.domain.usecase.ObserveReportsUseCase
import com.motorrental.domain.usecase.StartRentalUseCase
import com.motorrental.domain.usecase.StartRentalGroupUseCase
import com.motorrental.domain.usecase.SyncOverdueRentalsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class RentalBusinessRulesTest {

    private class TestClock(var current: Instant) : TimeProvider {
        override fun nowInstant(): Instant = current
        override fun zoneId(): ZoneId = ZoneId.of("America/Bogota")
    }

    private class NoOpLogger : AppLogger {
        override suspend fun log(level: LogLevel, tag: String, message: String, detail: String?) = Unit
    }

    private class RecordingScheduler : RentalAlertScheduler {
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

    private class MemorySettings(initial: AppSettings = AppSettings()) : SettingsRepository {
        val flow = MutableStateFlow(initial)
        override fun observeSettings(): Flow<AppSettings> = flow
        override suspend fun getSettings(): AppSettings = flow.value
        override suspend fun updateThemeMode(themeMode: ThemeMode) = flow.update { it.copy(themeMode = themeMode) }
        override suspend fun updateRoundingPolicy(policy: RoundingPolicy) = flow.update { it.copy(roundingPolicy = policy) }
        override suspend fun updateGracePeriodMinutes(minutes: Int) = flow.update { it.copy(gracePeriodMinutes = minutes) }
        override suspend fun updateNotificationsEnabled(enabled: Boolean) = flow.update { it.copy(notificationsEnabled = enabled) }
        override suspend fun updateBusinessName(name: String) = flow.update { it.copy(businessName = name) }
    }

    private class MemoryStore(initialMotos: List<Motorcycle>) : MotorcycleRepository, RentalRepository {
        val motos = MutableStateFlow(initialMotos.associateBy { it.id })
        val rentals = MutableStateFlow<Map<String, Rental>>(emptyMap())

        override fun observeActiveMotorcycles() = motos.map { m -> m.values.filter { it.isActive } }
        override fun observeAllMotorcycles() = motos.map { it.values.toList() }
        override fun observeMotorcycleById(id: String) = motos.map { it[id] }
        override suspend fun getMotorcycleById(id: String) = motos.value[id]
        override suspend fun insertMotorcycle(motorcycle: Motorcycle): AppResult<Unit> {
            motos.update { it + (motorcycle.id to motorcycle) }
            return AppResult.Success(Unit)
        }
        override suspend fun insertMotorcycles(motorcycles: List<Motorcycle>): AppResult<Unit> {
            motos.update { it + motorcycles.associateBy { m -> m.id } }
            return AppResult.Success(Unit)
        }
        override suspend fun updateMotorcycle(motorcycle: Motorcycle): AppResult<Unit> {
            motos.update { it + (motorcycle.id to motorcycle) }
            return AppResult.Success(Unit)
        }
        override suspend fun updateStatusIfAllowed(id: String, newStatus: MotorcycleStatus, updatedAt: Instant): AppResult<Unit> {
            if (getActiveRentalForMotorcycle(id) != null) return AppResult.Error(AppError.Conflict("Ocupada"))
            val m = motos.value[id] ?: return AppResult.Error(AppError.NotFound("No existe"))
            motos.update { it + (id to m.copy(status = newStatus, updatedAt = updatedAt)) }
            return AppResult.Success(Unit)
        }
        override suspend fun deactivateMotorcycle(id: String, updatedAt: Instant): AppResult<Unit> {
            if (getActiveRentalForMotorcycle(id) != null) return AppResult.Error(AppError.Conflict("Ocupada"))
            val m = motos.value[id] ?: return AppResult.Error(AppError.NotFound("No existe"))
            motos.update { it + (id to m.copy(isActive = false, updatedAt = updatedAt)) }
            return AppResult.Success(Unit)
        }
        override fun observeActiveRentals() = rentals.map { r -> r.values.filter { !it.isFinished } }
        override fun observeCompletedRentals() = rentals.map { r -> r.values.filter { it.isFinished } }
        override fun observeAllRentals() = rentals.map { it.values.toList() }
        override fun observeRentalById(id: String) = rentals.map { it[id] }
        override fun observeRentalsForMotorcycle(motorcycleId: String) =
            rentals.map { r -> r.values.filter { it.motorcycleId == motorcycleId } }
        override suspend fun getRentalById(id: String) = rentals.value[id]
        override suspend fun getActiveRentalForMotorcycle(motorcycleId: String) =
            rentals.value.values.firstOrNull { it.motorcycleId == motorcycleId && !it.isFinished }

        override suspend fun startRentalTransaction(
            rentalId: String,
            motorcycleId: String,
            startedAt: Instant,
            contractedMinutes: Int,
            plannedEndAt: Instant,
            initialAmountCop: Long,
        ): AppResult<Rental> {
            val m = motos.value[motorcycleId] ?: return AppResult.Error(AppError.NotFound("No existe"))
            if (m.status != MotorcycleStatus.AVAILABLE || getActiveRentalForMotorcycle(motorcycleId) != null) {
                return AppResult.Error(AppError.Conflict("No disponible"))
            }
            val r = Rental(
                id = rentalId,
                motorcycleId = motorcycleId,
                motorcycleReferenceSnapshot = m.reference,
                motorcycleColorNameSnapshot = m.colorName,
                motorcycleColorHexSnapshot = m.colorHex,
                startedAt = startedAt,
                contractedMinutes = contractedMinutes,
                plannedEndAt = plannedEndAt,
                initialAmountCop = initialAmountCop,
                totalAmountCop = initialAmountCop,
                status = RentalStatus.ACTIVE,
            )
            rentals.update { it + (rentalId to r) }
            motos.update { it + (motorcycleId to m.copy(status = MotorcycleStatus.RENTED)) }
            return AppResult.Success(r)
        }

        override suspend fun startRentalGroupTransaction(
            groupId: String,
            motorcycleIds: List<String>,
            startedAt: Instant,
            contractedMinutes: Int,
            plannedEndAt: Instant,
            initialAmountCop: Long,
        ): AppResult<List<Rental>> {
            val selected = motorcycleIds.mapNotNull { motos.value[it] }
            if (selected.size != motorcycleIds.size || selected.any { it.status != MotorcycleStatus.AVAILABLE }) {
                return AppResult.Error(AppError.Conflict("No disponible"))
            }
            val list = selected.map { m ->
                Rental(
                    id = java.util.UUID.randomUUID().toString(), motorcycleId = m.id,
                    motorcycleReferenceSnapshot = m.reference, motorcycleColorNameSnapshot = m.colorName,
                    motorcycleColorHexSnapshot = m.colorHex, startedAt = startedAt,
                    contractedMinutes = contractedMinutes, plannedEndAt = plannedEndAt,
                    initialAmountCop = initialAmountCop, totalAmountCop = initialAmountCop,
                    groupId = groupId, status = RentalStatus.ACTIVE,
                )
            }
            rentals.update { it + list.associateBy(Rental::id) }
            motos.update { it + selected.associate { m -> m.id to m.copy(status = MotorcycleStatus.RENTED) } }
            return AppResult.Success(list)
        }

        override suspend fun confirmReturnTransaction(
            rentalId: String,
            returnedAt: Instant,
            pricing: PricingBreakdown,
        ): AppResult<Rental> {
            val r = rentals.value[rentalId] ?: return AppResult.Error(AppError.NotFound("No existe"))
            if (r.isFinished) return AppResult.Error(AppError.Conflict("Ya finalizado"))
            val completed = r.copy(
                returnedAt = returnedAt,
                extraMinutes = pricing.extraMinutes,
                additionalAmountCop = pricing.additionalAmountCop,
                totalAmountCop = pricing.totalAmountCop,
                roundingPolicyApplied = pricing.roundingPolicy,
                status = RentalStatus.COMPLETED,
            )
            rentals.update { it + (rentalId to completed) }
            val m = motos.value[r.motorcycleId]!!
            motos.update { it + (m.id to m.copy(status = MotorcycleStatus.AVAILABLE)) }
            return AppResult.Success(completed)
        }

        override suspend fun markOverdueRentals(now: Instant): Int {
            var updated = 0
            rentals.update { map ->
                map.mapValues { (_, r) ->
                    if (r.status == RentalStatus.ACTIVE && !now.isBefore(r.plannedEndAt)) {
                        updated++
                        r.copy(status = RentalStatus.OVERDUE)
                    } else {
                        r
                    }
                }
            }
            return updated
        }
    }

    private fun sampleMoto(id: String = "m1", status: MotorcycleStatus = MotorcycleStatus.AVAILABLE) = Motorcycle(
        id = id,
        reference = "Naranja 7",
        colorName = "Naranja",
        colorHex = 0xFFEA580C,
        status = status,
        createdAt = Instant.parse("2026-12-18T14:00:00Z"),
        updatedAt = Instant.parse("2026-12-18T14:00:00Z"),
    )

    @Test
    fun `start rental marks motorcycle RENTED and rejects duplicates and short duration`() = runTest {
        val clock = TestClock(Instant.parse("2026-12-18T15:00:00Z"))
        val store = MemoryStore(listOf(sampleMoto("m1")))
        val scheduler = RecordingScheduler()
        val startUseCase = StartRentalUseCase(
            rentalRepository = store,
            settingsRepository = MemorySettings(),
            calculator = RentalPricingCalculator(),
            timeProvider = clock,
            alertScheduler = scheduler,
            logger = NoOpLogger(),
        )

        val tooShort = startUseCase("m1", 15)
        assertTrue(tooShort is AppResult.Error)

        val started = startUseCase("m1", 20, rentalId = "r1")
        assertTrue(started is AppResult.Success)
        assertEquals(MotorcycleStatus.RENTED, store.getMotorcycleById("m1")?.status)
        assertTrue(scheduler.scheduled.containsKey("r1"))

        val duplicate = startUseCase("m1", 30, rentalId = "r2")
        assertTrue(duplicate is AppResult.Error)
    }

    @Test
    fun `group starts simultaneously and returning one motorcycle leaves the other rented`() = runTest {
        val clock = TestClock(Instant.parse("2026-12-18T15:00:00Z"))
        val store = MemoryStore(listOf(sampleMoto("m1"), sampleMoto("m2").copy(reference = "Azul 2")))
        val settings = MemorySettings()
        val scheduler = RecordingScheduler()
        val calculator = RentalPricingCalculator()
        val started = StartRentalGroupUseCase(store, settings, calculator, clock, scheduler, NoOpLogger())(
            listOf("m1", "m2"), 20,
        )
        assertTrue(started is AppResult.Success)
        val rentals = (started as AppResult.Success).data
        assertEquals(2, rentals.size)
        assertEquals(rentals[0].startedAt, rentals[1].startedAt)
        assertEquals(rentals[0].plannedEndAt, rentals[1].plannedEndAt)
        assertEquals(rentals[0].groupId, rentals[1].groupId)

        clock.current = clock.current.plusSeconds(25 * 60L)
        val returned = ConfirmReturnUseCase(store, settings, calculator, clock, scheduler, NoOpLogger())(
            rentals.first().id, clock.current,
        )
        assertTrue(returned is AppResult.Success)
        assertEquals(MotorcycleStatus.AVAILABLE, store.getMotorcycleById("m1")?.status)
        assertEquals(MotorcycleStatus.RENTED, store.getMotorcycleById("m2")?.status)
        assertEquals(RentalStatus.ACTIVE, store.getRentalById(rentals.last().id)?.status)
    }

    @Test
    fun `overdue timer NEVER releases motorcycle until manual return confirmation`() = runTest {
        val clock = TestClock(Instant.parse("2026-12-18T15:00:00Z"))
        val store = MemoryStore(listOf(sampleMoto("m1")))
        val settings = MemorySettings()
        val scheduler = RecordingScheduler()
        val calc = RentalPricingCalculator()
        val logger = NoOpLogger()

        val startUseCase = StartRentalUseCase(store, settings, calc, clock, scheduler, logger)
        val syncOverdue = SyncOverdueRentalsUseCase(store, clock, logger)
        val changeStatus = ChangeMotorcycleStatusUseCase(store, store, clock, logger)
        val confirmReturn = ConfirmReturnUseCase(store, settings, calc, clock, scheduler, logger)

        assertTrue(startUseCase("m1", 20, rentalId = "r1") is AppResult.Success)

        // Advance 30 minutes (10 minutes overdue!)
        clock.current = clock.current.plusSeconds(30 * 60L)
        val marked = syncOverdue(clock.current)
        assertEquals(1, marked)

        // Critical invariant: rental is OVERDUE, motorcycle is STILL RENTED!
        assertEquals(RentalStatus.OVERDUE, store.getRentalById("r1")?.status)
        assertEquals(MotorcycleStatus.RENTED, store.getMotorcycleById("m1")?.status)

        // Manual status change while overdue must be blocked
        assertTrue(changeStatus("m1", MotorcycleStatus.AVAILABLE) is AppResult.Error)

        // Reports & Dashboard MUST NOT count active/overdue rental as collected revenue
        val dashboard = ObserveDashboardUseCase(store, store, clock)(flowOf(clock.current)).first()
        assertEquals(0L, dashboard.todayCompletedRevenueCop)
        assertEquals(1, dashboard.overdueCount)
        assertEquals(1, dashboard.rentedCount)
        assertEquals(0, dashboard.availableCount)

        // Confirm manual return
        val returned = confirmReturn("r1", clock.current)
        assertTrue(returned is AppResult.Success)
        val completed = (returned as AppResult.Success).data
        assertEquals(RentalStatus.COMPLETED, completed.status)
        assertEquals(10, completed.extraMinutes)
        assertEquals(5_000L, completed.additionalAmountCop)
        assertEquals(15_000L, completed.totalAmountCop)
        assertNotNull(completed.returnedAt)
        assertEquals(MotorcycleStatus.AVAILABLE, store.getMotorcycleById("m1")?.status)
        assertTrue(scheduler.cancelled.contains("r1"))

        // Double return must fail cleanly
        assertTrue(confirmReturn("r1", clock.current) is AppResult.Error)

        // Now revenue IS counted!
        val reports = ObserveReportsUseCase(store, store, clock)(
            flowOf(ObserveReportsUseCase.ReportQuery()),
        ).first()
        assertEquals(15_000L, reports.dayRevenueCop)
        assertEquals(1, reports.periodRentalsCount)
    }

    @Test
    fun `active rental survives recovery and preserves overdue status across midnight`() = runTest {
        val start = Instant.parse("2026-12-19T04:50:00Z") // 23:50 local
        val clock = TestClock(start)
        val store = MemoryStore(listOf(sampleMoto("m1")))
        val startUseCase = StartRentalUseCase(
            store, MemorySettings(), RentalPricingCalculator(), clock, RecordingScheduler(), NoOpLogger(),
        )
        assertTrue(startUseCase("m1", 20, rentalId = "r-midnight") is AppResult.Success)

        // Simulate app closed & reopened at 00:15 next day
        val reopenedAt = start.plusSeconds(25 * 60L)
        clock.current = reopenedAt
        val recovered = store.getActiveRentalForMotorcycle("m1")
        assertNotNull(recovered)
        assertEquals(RentalStatus.OVERDUE, recovered!!.effectiveStatus(reopenedAt))
        assertEquals(-5 * 60_000L, recovered.remainingMillis(reopenedAt))
    }
}
