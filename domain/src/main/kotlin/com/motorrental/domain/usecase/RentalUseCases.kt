package com.motorrental.domain.usecase

import com.motorrental.core.common.AppError
import com.motorrental.core.common.AppLogger
import com.motorrental.core.common.AppResult
import com.motorrental.core.common.TimeProvider
import com.motorrental.domain.model.PricingBreakdown
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.ReturnSummary
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.pricing.RentalPricingCalculator
import com.motorrental.domain.repository.RentalAlertScheduler
import com.motorrental.domain.repository.RentalRepository
import com.motorrental.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

class CalculateRentalPriceUseCase @Inject constructor(
    private val calculator: RentalPricingCalculator,
) {
    fun initialPriceCop(contractedMinutes: Int): AppResult<Long> {
        if (!calculator.validateContractedDuration(contractedMinutes)) {
            return AppResult.Error(
                AppError.Validation(
                    "La duración debe estar entre ${RentalPricingCalculator.MIN_DURATION_MINUTES} y ${RentalPricingCalculator.MAX_DURATION_MINUTES} minutos.",
                ),
            )
        }
        return AppResult.Success(calculator.calculateInitialAmountCop(contractedMinutes))
    }

    fun calculateLiveBreakdown(
        rental: Rental,
        now: Instant,
        policy: RoundingPolicy,
        gracePeriodMinutes: Int,
    ): PricingBreakdown = calculator.calculateBreakdown(
        contractedMinutes = rental.contractedMinutes,
        plannedEndAt = rental.plannedEndAt,
        returnedAt = now,
        policy = policy,
        gracePeriodMinutes = gracePeriodMinutes,
    )
}

class StartRentalUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
    private val settingsRepository: SettingsRepository,
    private val calculator: RentalPricingCalculator,
    private val timeProvider: TimeProvider,
    private val alertScheduler: RentalAlertScheduler,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(
        motorcycleId: String,
        contractedMinutes: Int,
        rentalId: String = UUID.randomUUID().toString(),
    ): AppResult<Rental> {
        if (motorcycleId.isBlank()) {
            return AppResult.Error(AppError.Validation("Selecciona una motocicleta disponible."))
        }
        if (!calculator.validateContractedDuration(contractedMinutes)) {
            return AppResult.Error(
                AppError.Validation(
                    "La duración mínima de alquiler es de ${RentalPricingCalculator.MIN_DURATION_MINUTES} minutos.",
                ),
            )
        }

        val startedAt = timeProvider.nowInstant()
        val plannedEndAt = calculator.calculatePlannedEndAt(startedAt, contractedMinutes)
        val initialAmountCop = calculator.calculateInitialAmountCop(contractedMinutes)

        val result = rentalRepository.startRentalTransaction(
            rentalId = rentalId,
            motorcycleId = motorcycleId,
            startedAt = startedAt,
            contractedMinutes = contractedMinutes,
            plannedEndAt = plannedEndAt,
            initialAmountCop = initialAmountCop,
        )

        when (result) {
            is AppResult.Success -> {
                val rental = result.data
                val settings = settingsRepository.getSettings()
                if (settings.notificationsEnabled) {
                    alertScheduler.scheduleExpiryAlert(
                        rentalId = rental.id,
                        motorcycleReference = rental.motorcycleReferenceSnapshot,
                        plannedEndAt = rental.plannedEndAt,
                    )
                }
                logger.info(
                    tag = "Rental",
                    message = "Alquiler iniciado: ${rental.motorcycleReferenceSnapshot} (${contractedMinutes}m)",
                    detail = "id=${rental.id}, totalInicial=$initialAmountCop",
                )
            }
            is AppResult.Error -> {
                logger.warn(
                    tag = "Rental",
                    message = "No se pudo iniciar alquiler",
                    detail = "motorcycleId=$motorcycleId, error=${result.error.message}",
                )
            }
        }
        return result
    }
}

class StartRentalGroupUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
    private val settingsRepository: SettingsRepository,
    private val calculator: RentalPricingCalculator,
    private val timeProvider: TimeProvider,
    private val alertScheduler: RentalAlertScheduler,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(motorcycleIds: List<String>, contractedMinutes: Int): AppResult<List<Rental>> {
        if (motorcycleIds.isEmpty()) {
            return AppResult.Error(AppError.Validation("Selecciona al menos una motocicleta."))
        }
        if (!calculator.validateContractedDuration(contractedMinutes)) {
            return AppResult.Error(AppError.Validation("La duración del alquiler no es válida."))
        }
        val startedAt = timeProvider.nowInstant()
        val plannedEndAt = calculator.calculatePlannedEndAt(startedAt, contractedMinutes)
        val result = rentalRepository.startRentalGroupTransaction(
            groupId = UUID.randomUUID().toString(),
            motorcycleIds = motorcycleIds,
            startedAt = startedAt,
            contractedMinutes = contractedMinutes,
            plannedEndAt = plannedEndAt,
            initialAmountCop = calculator.calculateInitialAmountCop(contractedMinutes),
        )
        if (result is AppResult.Success) {
            if (settingsRepository.getSettings().notificationsEnabled) {
                result.data.forEach { rental ->
                    alertScheduler.scheduleExpiryAlert(rental.id, rental.motorcycleReferenceSnapshot, rental.plannedEndAt)
                }
            }
            logger.info("RentalGroup", "Alquiler grupal iniciado", "groupId=${result.data.first().groupId}, motos=${result.data.size}")
        }
        return result
    }
}

class ObserveRentalGroupUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
) {
    operator fun invoke(groupId: String): Flow<List<Rental>> =
        rentalRepository.observeAllRentals().map { rentals -> rentals.filter { it.groupId == groupId } }
}

class PreviewReturnSummaryUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
    private val settingsRepository: SettingsRepository,
    private val calculator: RentalPricingCalculator,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        rentalId: String,
        atInstant: Instant = timeProvider.nowInstant(),
    ): AppResult<ReturnSummary> {
        val rental = rentalRepository.getRentalById(rentalId)
            ?: return AppResult.Error(AppError.NotFound("No se encontró el alquiler solicitado."))

        if (rental.isFinished) {
            return AppResult.Error(AppError.Conflict("Este alquiler ya fue finalizado."))
        }

        val settings = settingsRepository.getSettings()
        val pricing = calculator.calculateBreakdown(
            contractedMinutes = rental.contractedMinutes,
            plannedEndAt = rental.plannedEndAt,
            returnedAt = atInstant,
            policy = settings.roundingPolicy,
            gracePeriodMinutes = settings.gracePeriodMinutes,
        )
        val overdueMillis = (atInstant.toEpochMilli() - rental.plannedEndAt.toEpochMilli()).coerceAtLeast(0L)
        return AppResult.Success(
            ReturnSummary(
                rental = rental,
                returnedAt = atInstant,
                overdueMillis = overdueMillis,
                pricing = pricing,
            ),
        )
    }
}

class ConfirmReturnUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
    private val settingsRepository: SettingsRepository,
    private val calculator: RentalPricingCalculator,
    private val timeProvider: TimeProvider,
    private val alertScheduler: RentalAlertScheduler,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(
        rentalId: String,
        returnedAt: Instant = timeProvider.nowInstant(),
        pricingOverride: PricingBreakdown? = null,
    ): AppResult<Rental> {
        val rental = rentalRepository.getRentalById(rentalId)
            ?: return AppResult.Error(AppError.NotFound("No se encontró el alquiler solicitado."))

        if (rental.isFinished) {
            return AppResult.Error(AppError.Conflict("La devolución de este alquiler ya fue confirmada."))
        }

        val settings = settingsRepository.getSettings()
        val suggested = calculator.calculateBreakdown(
            contractedMinutes = rental.contractedMinutes,
            plannedEndAt = rental.plannedEndAt,
            returnedAt = returnedAt,
            policy = settings.roundingPolicy,
            gracePeriodMinutes = settings.gracePeriodMinutes,
        )
        val pricing = pricingOverride?.copy(
            initialAmountCop = rental.initialAmountCop,
            totalAmountCop = rental.initialAmountCop + pricingOverride.additionalAmountCop,
        ) ?: suggested

        val result = rentalRepository.confirmReturnTransaction(
            rentalId = rentalId,
            returnedAt = returnedAt,
            pricing = pricing,
        )

        when (result) {
            is AppResult.Success -> {
                alertScheduler.cancelExpiryAlert(rentalId)
                logger.info(
                    tag = "Rental",
                    message = "Devolución confirmada: ${result.data.motorcycleReferenceSnapshot}",
                    detail = "id=$rentalId, extraMin=${pricing.extraMinutes}, total=${pricing.totalAmountCop}",
                )
            }
            is AppResult.Error -> {
                logger.error(
                    tag = "Rental",
                    message = "Error al confirmar devolución",
                    detail = "id=$rentalId, error=${result.error.message}",
                )
            }
        }
        return result
    }
}

class SyncOverdueRentalsUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
    private val timeProvider: TimeProvider,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(now: Instant = timeProvider.nowInstant()): Int {
        val updated = rentalRepository.markOverdueRentals(now)
        if (updated > 0) {
            logger.warn(
                tag = "Timer",
                message = "$updated alquiler(es) pasaron a estado VENCIDO",
                detail = "La motocicleta permanece ocupada hasta confirmar devolución.",
            )
        }
        return updated
    }
}

class ObserveActiveRentalsUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
) {
    operator fun invoke(): Flow<List<Rental>> = rentalRepository.observeActiveRentals()
}

class ObserveRentalByIdUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
) {
    operator fun invoke(rentalId: String): Flow<Rental?> = rentalRepository.observeRentalById(rentalId)
}

class ObserveAllRentalsUseCase @Inject constructor(
    private val rentalRepository: RentalRepository,
) {
    operator fun invoke(): Flow<List<Rental>> = rentalRepository.observeAllRentals()
}
