package com.motorrental.data.mapper

import com.motorrental.core.database.entity.AppLogEntity
import com.motorrental.core.database.entity.MotorcycleEntity
import com.motorrental.core.database.entity.RentalEntity
import com.motorrental.domain.model.AppLogEntry
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import com.motorrental.domain.model.RoundingPolicy
import java.time.Instant

fun MotorcycleEntity.toDomain(): Motorcycle = Motorcycle(
    id = id,
    reference = reference,
    colorName = colorName,
    colorHex = colorHex,
    brand = brand,
    model = model,
    plate = plate,
    imageUri = imageUri,
    status = runCatching { MotorcycleStatus.valueOf(status) }.getOrDefault(MotorcycleStatus.OUT_OF_SERVICE),
    isActive = isActive,
    sortOrder = sortOrder,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun Motorcycle.toEntity(): MotorcycleEntity = MotorcycleEntity(
    id = id,
    reference = reference,
    colorName = colorName,
    colorHex = colorHex,
    brand = brand,
    model = model,
    plate = plate,
    imageUri = imageUri,
    status = status.name,
    isActive = isActive,
    sortOrder = sortOrder,
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli(),
)

fun RentalEntity.toDomain(): Rental = Rental(
    id = id,
    motorcycleId = motorcycleId,
    motorcycleReferenceSnapshot = motorcycleReferenceSnapshot,
    motorcycleColorNameSnapshot = motorcycleColorNameSnapshot,
    motorcycleColorHexSnapshot = motorcycleColorHexSnapshot,
    startedAt = Instant.ofEpochMilli(startedAt),
    contractedMinutes = contractedMinutes,
    plannedEndAt = Instant.ofEpochMilli(plannedEndAt),
    returnedAt = returnedAt?.let(Instant::ofEpochMilli),
    extraMinutes = extraMinutes,
    initialAmountCop = initialAmountCop,
    additionalAmountCop = additionalAmountCop,
    totalAmountCop = totalAmountCop,
    roundingPolicyApplied = roundingPolicyApplied?.let {
        runCatching { RoundingPolicy.valueOf(it) }.getOrNull()
    },
    surchargeCollected = surchargeCollected,
    groupId = groupId,
    status = runCatching { RentalStatus.valueOf(status) }.getOrDefault(RentalStatus.ACTIVE),
)

fun AppLogEntity.toDomain(): AppLogEntry = AppLogEntry(
    id = id,
    timestamp = Instant.ofEpochMilli(timestamp),
    level = level,
    tag = tag,
    message = message,
    detail = detail,
)
