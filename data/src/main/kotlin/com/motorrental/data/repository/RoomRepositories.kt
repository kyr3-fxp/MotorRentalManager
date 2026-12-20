package com.motorrental.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.motorrental.core.common.AppError
import com.motorrental.core.common.AppLogger
import com.motorrental.core.common.AppResult
import com.motorrental.core.common.LogLevel
import com.motorrental.core.common.TimeProvider
import com.motorrental.core.database.MotorRentalDatabase
import com.motorrental.core.database.dao.AppLogDao
import com.motorrental.core.database.dao.MotorcycleDao
import com.motorrental.core.database.dao.RentalDao
import com.motorrental.core.database.entity.AppLogEntity
import com.motorrental.core.database.entity.RentalEntity
import com.motorrental.core.database.entity.RentalGroupEntity
import com.motorrental.data.mapper.toDomain
import com.motorrental.data.mapper.toEntity
import com.motorrental.domain.model.AppLogEntry
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.PricingBreakdown
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import com.motorrental.domain.repository.AppLogRepository
import com.motorrental.domain.repository.MotorcycleRepository
import com.motorrental.domain.repository.RentalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomMotorcycleRepository @Inject constructor(
    private val database: MotorRentalDatabase,
    private val motorcycleDao: MotorcycleDao,
    private val rentalDao: RentalDao,
) : MotorcycleRepository {
    override fun observeActiveMotorcycles(): Flow<List<Motorcycle>> =
        motorcycleDao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeAllMotorcycles(): Flow<List<Motorcycle>> =
        motorcycleDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeMotorcycleById(id: String): Flow<Motorcycle?> =
        motorcycleDao.observeById(id).map { it?.toDomain() }

    override suspend fun getMotorcycleById(id: String): Motorcycle? =
        motorcycleDao.getById(id)?.toDomain()

    override suspend fun insertMotorcycle(motorcycle: Motorcycle): AppResult<Unit> = runDb {
        motorcycleDao.insert(motorcycle.toEntity())
    }

    override suspend fun insertMotorcycles(motorcycles: List<Motorcycle>): AppResult<Unit> = runDb {
        database.withTransaction {
            motorcycleDao.insertAll(motorcycles.map { it.toEntity() })
        }
    }

    override suspend fun updateMotorcycle(motorcycle: Motorcycle): AppResult<Unit> = runDb {
        val updated = motorcycleDao.update(motorcycle.toEntity())
        if (updated == 0) {
            return@runDb throw IllegalStateException("Motocicleta no encontrada para actualizar.")
        }
    }

    override suspend fun updateStatusIfAllowed(
        id: String,
        newStatus: MotorcycleStatus,
        updatedAt: Instant,
    ): AppResult<Unit> = try {
        database.withTransaction {
            val active = rentalDao.getActiveForMotorcycle(id)
            if (active != null) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("No se puede cambiar el estado mientras exista un alquiler activo o vencido."),
                )
            }
            val updated = motorcycleDao.updateStatus(id, newStatus.name, updatedAt.toEpochMilli())
            if (updated == 0) {
                AppResult.Error(AppError.NotFound("Motocicleta no encontrada."))
            } else {
                AppResult.Success(Unit)
            }
        }
    } catch (t: Throwable) {
        AppResult.Error(AppError.Persistence("Error al actualizar estado de la motocicleta.", t))
    }

    override suspend fun deactivateMotorcycle(id: String, updatedAt: Instant): AppResult<Unit> = try {
        database.withTransaction {
            val active = rentalDao.getActiveForMotorcycle(id)
            if (active != null) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("No se puede desactivar una motocicleta con alquiler activo."),
                )
            }
            val updated = motorcycleDao.deactivate(id, updatedAt.toEpochMilli())
            if (updated == 0) {
                AppResult.Error(AppError.NotFound("Motocicleta no encontrada."))
            } else {
                AppResult.Success(Unit)
            }
        }
    } catch (t: Throwable) {
        AppResult.Error(AppError.Persistence("Error al desactivar la motocicleta.", t))
    }

    private suspend fun runDb(block: suspend () -> Unit): AppResult<Unit> = try {
        block()
        AppResult.Success(Unit)
    } catch (e: SQLiteConstraintException) {
        AppResult.Error(AppError.Conflict("Conflicto de integridad en la base de datos: ${e.message}"))
    } catch (t: Throwable) {
        AppResult.Error(AppError.Persistence(t.message ?: "Error de persistencia.", t))
    }
}

@Singleton
class RoomRentalRepository @Inject constructor(
    private val database: MotorRentalDatabase,
    private val motorcycleDao: MotorcycleDao,
    private val rentalDao: RentalDao,
) : RentalRepository {
    override fun observeActiveRentals(): Flow<List<Rental>> =
        rentalDao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeCompletedRentals(): Flow<List<Rental>> =
        rentalDao.observeCompleted().map { list -> list.map { it.toDomain() } }

    override fun observeAllRentals(): Flow<List<Rental>> =
        rentalDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeRentalById(id: String): Flow<Rental?> =
        rentalDao.observeById(id).map { it?.toDomain() }

    override fun observeRentalsForMotorcycle(motorcycleId: String): Flow<List<Rental>> =
        rentalDao.observeForMotorcycle(motorcycleId).map { list -> list.map { it.toDomain() } }

    override suspend fun getRentalById(id: String): Rental? =
        rentalDao.getById(id)?.toDomain()

    override suspend fun getActiveRentalForMotorcycle(motorcycleId: String): Rental? =
        rentalDao.getActiveForMotorcycle(motorcycleId)?.toDomain()

    override suspend fun startRentalGroupTransaction(
        groupId: String,
        motorcycleIds: List<String>,
        startedAt: Instant,
        contractedMinutes: Int,
        plannedEndAt: Instant,
        initialAmountCop: Long,
    ): AppResult<List<Rental>> = try {
        database.withTransaction {
            val ids = motorcycleIds.distinct()
            if (ids.isEmpty() || ids.size != motorcycleIds.size) {
                return@withTransaction AppResult.Error(AppError.Validation("Selecciona al menos una moto sin repetirla."))
            }
            val motorcycles = ids.map { id ->
                motorcycleDao.getById(id) ?: return@withTransaction AppResult.Error(
                    AppError.NotFound("No se encontró una de las motocicletas seleccionadas."),
                )
            }
            val unavailable = motorcycles.firstOrNull { !it.isActive || it.status != MotorcycleStatus.AVAILABLE.name }
            if (unavailable != null) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("La motocicleta ${unavailable.reference} ya no está disponible."),
                )
            }
            if (ids.any { rentalDao.getActiveForMotorcycle(it) != null }) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("Una motocicleta seleccionada ya tiene un alquiler activo."),
                )
            }

            rentalDao.insertGroup(
                RentalGroupEntity(
                    id = groupId,
                    startedAt = startedAt.toEpochMilli(),
                    contractedMinutes = contractedMinutes,
                    plannedEndAt = plannedEndAt.toEpochMilli(),
                    status = "ACTIVE",
                ),
            )
            val entities = motorcycles.map { moto ->
                RentalEntity(
                    id = java.util.UUID.randomUUID().toString(),
                    motorcycleId = moto.id,
                    motorcycleReferenceSnapshot = moto.reference,
                    motorcycleColorNameSnapshot = moto.colorName,
                    motorcycleColorHexSnapshot = moto.colorHex,
                    startedAt = startedAt.toEpochMilli(),
                    contractedMinutes = contractedMinutes,
                    plannedEndAt = plannedEndAt.toEpochMilli(),
                    initialAmountCop = initialAmountCop,
                    totalAmountCop = initialAmountCop,
                    groupId = groupId,
                    status = RentalStatus.ACTIVE.name,
                )
            }
            rentalDao.insertAll(entities)
            motorcycles.forEach { moto ->
                motorcycleDao.updateStatus(moto.id, MotorcycleStatus.RENTED.name, startedAt.toEpochMilli())
            }
            AppResult.Success(entities.map { it.toDomain() })
        }
    } catch (e: SQLiteConstraintException) {
        AppResult.Error(AppError.Conflict("Una motocicleta del grupo dejó de estar disponible."))
    } catch (t: Throwable) {
        AppResult.Error(AppError.Persistence(t.message ?: "No se pudo iniciar el alquiler grupal.", t))
    }

    override suspend fun startRentalTransaction(
        rentalId: String,
        motorcycleId: String,
        startedAt: Instant,
        contractedMinutes: Int,
        plannedEndAt: Instant,
        initialAmountCop: Long,
    ): AppResult<Rental> = try {
        database.withTransaction {
            val moto = motorcycleDao.getById(motorcycleId)
                ?: return@withTransaction AppResult.Error(
                    AppError.NotFound("La motocicleta seleccionada no existe."),
                )
            if (!moto.isActive) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("La motocicleta está desactivada."),
                )
            }
            if (moto.status != MotorcycleStatus.AVAILABLE.name) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("La motocicleta ${moto.reference} no está disponible en este momento."),
                )
            }
            val existingActive = rentalDao.getActiveForMotorcycle(motorcycleId)
            if (existingActive != null) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("La motocicleta ${moto.reference} ya tiene un alquiler activo o vencido."),
                )
            }

            val entity = RentalEntity(
                id = rentalId,
                motorcycleId = motorcycleId,
                motorcycleReferenceSnapshot = moto.reference,
                motorcycleColorNameSnapshot = moto.colorName,
                motorcycleColorHexSnapshot = moto.colorHex,
                startedAt = startedAt.toEpochMilli(),
                contractedMinutes = contractedMinutes,
                plannedEndAt = plannedEndAt.toEpochMilli(),
                returnedAt = null,
                extraMinutes = 0,
                initialAmountCop = initialAmountCop,
                additionalAmountCop = 0L,
                totalAmountCop = initialAmountCop,
                roundingPolicyApplied = null,
                status = RentalStatus.ACTIVE.name,
            )
            rentalDao.insert(entity)
            motorcycleDao.updateStatus(
                id = motorcycleId,
                status = MotorcycleStatus.RENTED.name,
                updatedAt = startedAt.toEpochMilli(),
            )
            AppResult.Success(entity.toDomain())
        }
    } catch (e: SQLiteConstraintException) {
        AppResult.Error(
            AppError.Conflict("Esta motocicleta ya tiene un alquiler registrado en curso."),
        )
    } catch (t: Throwable) {
        AppResult.Error(AppError.Persistence(t.message ?: "No se pudo iniciar el alquiler.", t))
    }

    override suspend fun confirmReturnTransaction(
        rentalId: String,
        returnedAt: Instant,
        pricing: PricingBreakdown,
    ): AppResult<Rental> = try {
        database.withTransaction {
            val existing = rentalDao.getById(rentalId)
                ?: return@withTransaction AppResult.Error(
                    AppError.NotFound("No se encontró el alquiler a devolver."),
                )
            if (existing.status == RentalStatus.COMPLETED.name) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("Este alquiler ya fue devuelto anteriormente."),
                )
            }

            val rows = rentalDao.completeRental(
                rentalId = rentalId,
                returnedAt = returnedAt.toEpochMilli(),
                extraMinutes = pricing.extraMinutes,
                additionalAmountCop = pricing.additionalAmountCop,
                surchargeCollected = pricing.additionalAmountCop > 0L,
                totalAmountCop = pricing.totalAmountCop,
                roundingPolicyApplied = pricing.roundingPolicy.name,
            )
            if (rows == 0) {
                return@withTransaction AppResult.Error(
                    AppError.Conflict("El estado del alquiler cambió antes de confirmar la devolución."),
                )
            }

            motorcycleDao.updateStatus(
                id = existing.motorcycleId,
                status = MotorcycleStatus.AVAILABLE.name,
                updatedAt = returnedAt.toEpochMilli(),
            )
            existing.groupId?.let { groupId ->
                val remaining = rentalDao.getActiveForGroup(groupId)
                rentalDao.updateGroupStatus(groupId, if (remaining == null) "COMPLETED" else "PARTIALLY_RETURNED")
            }
            val updated = rentalDao.getById(rentalId)
                ?: return@withTransaction AppResult.Error(
                    AppError.Persistence("Error al recuperar el alquiler finalizado."),
                )
            AppResult.Success(updated.toDomain())
        }
    } catch (t: Throwable) {
        AppResult.Error(AppError.Persistence(t.message ?: "No se pudo confirmar la devolución.", t))
    }

    override suspend fun markOverdueRentals(now: Instant): Int =
        rentalDao.markOverdue(now.toEpochMilli())
}

@Singleton
class RoomAppLogRepository @Inject constructor(
    private val appLogDao: AppLogDao,
    private val timeProvider: TimeProvider,
) : AppLogRepository, AppLogger {
    override fun observeRecentLogs(limit: Int): Flow<List<AppLogEntry>> =
        appLogDao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    override suspend fun clearLogs() {
        appLogDao.clearAll()
    }

    override suspend fun log(level: LogLevel, tag: String, message: String, detail: String?) {
        runCatching {
            appLogDao.insert(
                AppLogEntity(
                    timestamp = timeProvider.nowMillis(),
                    level = level.name,
                    tag = tag,
                    message = message,
                    detail = detail,
                ),
            )
            appLogDao.trimOldLogs()
        }
    }
}
