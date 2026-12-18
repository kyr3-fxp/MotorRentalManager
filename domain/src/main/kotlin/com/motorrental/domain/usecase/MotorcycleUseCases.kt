package com.motorrental.domain.usecase

import com.motorrental.core.common.AppError
import com.motorrental.core.common.AppLogger
import com.motorrental.core.common.AppResult
import com.motorrental.core.common.TimeProvider
import com.motorrental.core.security.InputValidator
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.Rental
import com.motorrental.domain.repository.MotorcycleRepository
import com.motorrental.domain.repository.RentalRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject

class ObserveMotorcyclesUseCase @Inject constructor(
    private val motorcycleRepository: MotorcycleRepository,
) {
    operator fun invoke(includeInactive: Boolean = false): Flow<List<Motorcycle>> =
        if (includeInactive) {
            motorcycleRepository.observeAllMotorcycles()
        } else {
            motorcycleRepository.observeActiveMotorcycles()
        }
}

class ObserveMotorcycleDetailUseCase @Inject constructor(
    private val motorcycleRepository: MotorcycleRepository,
    private val rentalRepository: RentalRepository,
) {
    fun observeMotorcycle(id: String): Flow<Motorcycle?> =
        motorcycleRepository.observeMotorcycleById(id)

    fun observeHistory(id: String): Flow<List<Rental>> =
        rentalRepository.observeRentalsForMotorcycle(id)
}

class CreateMotorcycleUseCase @Inject constructor(
    private val motorcycleRepository: MotorcycleRepository,
    private val timeProvider: TimeProvider,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(
        reference: String,
        colorName: String,
        colorHex: Long,
        brand: String? = null,
        model: String? = null,
        plate: String? = null,
        imageUri: String? = null,
        status: MotorcycleStatus = MotorcycleStatus.AVAILABLE,
        sortOrder: Int = 0,
    ): AppResult<Motorcycle> {
        val cleanRef = InputValidator.sanitizeReference(reference)
        val cleanColor = InputValidator.sanitizeColorName(colorName)
        if (cleanRef.isBlank()) {
            return AppResult.Error(AppError.Validation("Ingresa un nombre o número de referencia."))
        }
        if (cleanColor.isBlank()) {
            return AppResult.Error(AppError.Validation("Ingresa o selecciona el color de la motocicleta."))
        }
        if (!InputValidator.isSafeImageUri(imageUri)) {
            return AppResult.Error(AppError.Validation("La URL o ruta de imagen no es válida."))
        }
        if (status == MotorcycleStatus.RENTED) {
            return AppResult.Error(
                AppError.Validation("Una moto nueva no puede crearse como ALQUILADA; inicia un alquiler."),
            )
        }

        val now = timeProvider.nowInstant()
        val motorcycle = Motorcycle(
            id = UUID.randomUUID().toString(),
            reference = cleanRef,
            colorName = cleanColor,
            colorHex = colorHex,
            brand = InputValidator.sanitizeOptionalText(brand),
            model = InputValidator.sanitizeOptionalText(model),
            plate = InputValidator.sanitizePlate(plate),
            imageUri = imageUri?.trim()?.ifBlank { null },
            status = status,
            isActive = true,
            sortOrder = sortOrder,
            createdAt = now,
            updatedAt = now,
        )

        val result = motorcycleRepository.insertMotorcycle(motorcycle)
        return when (result) {
            is AppResult.Success -> {
                logger.info("Fleet", "Motocicleta registrada: $cleanRef ($cleanColor)")
                AppResult.Success(motorcycle)
            }
            is AppResult.Error -> result
        }
    }
}

class CreateMotorcycleBatchUseCase @Inject constructor(
    private val motorcycleRepository: MotorcycleRepository,
    private val timeProvider: TimeProvider,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(
        prefix: String,
        count: Int,
        startNumber: Int,
        colorName: String,
        colorHex: Long,
        existingCount: Int,
    ): AppResult<Int> {
        if (count !in 1..100) {
            return AppResult.Error(AppError.Validation("La cantidad debe estar entre 1 y 100 motocicletas."))
        }
        val cleanPrefix = InputValidator.sanitizeReference(prefix).ifBlank { "Moto" }
        val cleanColor = InputValidator.sanitizeColorName(colorName).ifBlank { "Negra" }
        val now = timeProvider.nowInstant()
        val batch = (0 until count).map { idx ->
            val num = startNumber + idx
            Motorcycle(
                id = UUID.randomUUID().toString(),
                reference = "$cleanPrefix $num",
                colorName = cleanColor,
                colorHex = colorHex,
                status = MotorcycleStatus.AVAILABLE,
                isActive = true,
                sortOrder = existingCount + idx,
                createdAt = now,
                updatedAt = now,
            )
        }
        return when (val result = motorcycleRepository.insertMotorcycles(batch)) {
            is AppResult.Success -> {
                logger.info("Fleet", "Carga por lote completada: $count motos ($cleanPrefix)")
                AppResult.Success(batch.size)
            }
            is AppResult.Error -> result
        }
    }
}

class UpdateMotorcycleUseCase @Inject constructor(
    private val motorcycleRepository: MotorcycleRepository,
    private val timeProvider: TimeProvider,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(
        id: String,
        reference: String,
        colorName: String,
        colorHex: Long,
        brand: String?,
        model: String?,
        plate: String?,
        imageUri: String?,
    ): AppResult<Motorcycle> {
        val current = motorcycleRepository.getMotorcycleById(id)
            ?: return AppResult.Error(AppError.NotFound("No se encontró la motocicleta."))
        val cleanRef = InputValidator.sanitizeReference(reference)
        val cleanColor = InputValidator.sanitizeColorName(colorName)
        if (cleanRef.isBlank()) {
            return AppResult.Error(AppError.Validation("El nombre o referencia es obligatorio."))
        }
        if (cleanColor.isBlank()) {
            return AppResult.Error(AppError.Validation("El color es obligatorio."))
        }
        if (!InputValidator.isSafeImageUri(imageUri)) {
            return AppResult.Error(AppError.Validation("La URL o ruta de imagen no es válida."))
        }

        val updated = current.copy(
            reference = cleanRef,
            colorName = cleanColor,
            colorHex = colorHex,
            brand = InputValidator.sanitizeOptionalText(brand),
            model = InputValidator.sanitizeOptionalText(model),
            plate = InputValidator.sanitizePlate(plate),
            imageUri = imageUri?.trim()?.ifBlank { null },
            updatedAt = timeProvider.nowInstant(),
        )
        return when (val result = motorcycleRepository.updateMotorcycle(updated)) {
            is AppResult.Success -> {
                logger.info("Fleet", "Motocicleta actualizada: $cleanRef")
                AppResult.Success(updated)
            }
            is AppResult.Error -> result
        }
    }
}

class ChangeMotorcycleStatusUseCase @Inject constructor(
    private val motorcycleRepository: MotorcycleRepository,
    private val rentalRepository: RentalRepository,
    private val timeProvider: TimeProvider,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(
        id: String,
        newStatus: MotorcycleStatus,
    ): AppResult<Unit> {
        if (newStatus == MotorcycleStatus.RENTED) {
            return AppResult.Error(
                AppError.Validation("Para marcar una moto como ALQUILADA debes iniciar un alquiler."),
            )
        }
        val activeRental = rentalRepository.getActiveRentalForMotorcycle(id)
        if (activeRental != null) {
            return AppResult.Error(
                AppError.Conflict("Confirma primero la devolución del alquiler activo antes de cambiar el estado."),
            )
        }
        val result = motorcycleRepository.updateStatusIfAllowed(
            id = id,
            newStatus = newStatus,
            updatedAt = timeProvider.nowInstant(),
        )
        if (result is AppResult.Success) {
            logger.info("Fleet", "Estado actualizado para moto=$id -> $newStatus")
        }
        return result
    }
}

class DeactivateMotorcycleUseCase @Inject constructor(
    private val motorcycleRepository: MotorcycleRepository,
    private val rentalRepository: RentalRepository,
    private val timeProvider: TimeProvider,
    private val logger: AppLogger,
) {
    suspend operator fun invoke(id: String): AppResult<Unit> {
        val activeRental = rentalRepository.getActiveRentalForMotorcycle(id)
        if (activeRental != null) {
            return AppResult.Error(
                AppError.Conflict("No puedes desactivar una motocicleta con alquiler activo o vencido."),
            )
        }
        val result = motorcycleRepository.deactivateMotorcycle(id, timeProvider.nowInstant())
        if (result is AppResult.Success) {
            logger.info("Fleet", "Motocicleta desactivada (soft-delete): id=$id")
        }
        return result
    }
}
