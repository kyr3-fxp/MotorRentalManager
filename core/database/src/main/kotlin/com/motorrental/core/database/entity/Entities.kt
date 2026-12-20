package com.motorrental.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "motorcycles",
    indices = [
        Index(value = ["reference"]),
        Index(value = ["status"]),
        Index(value = ["isActive", "sortOrder"]),
    ],
)
data class MotorcycleEntity(
    @PrimaryKey
    val id: String,
    val reference: String,
    val colorName: String,
    val colorHex: Long,
    val brand: String? = null,
    val model: String? = null,
    val plate: String? = null,
    val imageUri: String? = null,
    val status: String,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "rentals",
    foreignKeys = [
        ForeignKey(
            entity = MotorcycleEntity::class,
            parentColumns = ["id"],
            childColumns = ["motorcycleId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["motorcycleId"]),
        Index(value = ["status"]),
        Index(value = ["startedAt"]),
        Index(value = ["returnedAt"]),
        Index(value = ["groupId"]),
    ],
)
data class RentalEntity(
    @PrimaryKey
    val id: String,
    val motorcycleId: String,
    @ColumnInfo(defaultValue = "''")
    val motorcycleReferenceSnapshot: String,
    @ColumnInfo(defaultValue = "''")
    val motorcycleColorNameSnapshot: String,
    @ColumnInfo(defaultValue = "4280098075")
    val motorcycleColorHexSnapshot: Long,
    val startedAt: Long,
    val contractedMinutes: Int,
    val plannedEndAt: Long,
    val returnedAt: Long? = null,
    val extraMinutes: Int = 0,
    val initialAmountCop: Long,
    val additionalAmountCop: Long = 0L,
    val totalAmountCop: Long,
    val roundingPolicyApplied: String? = null,
    @ColumnInfo(defaultValue = "0")
    val surchargeCollected: Boolean = true,
    val groupId: String? = null,
    val status: String,
)

@Entity(tableName = "rental_groups", indices = [Index(value = ["startedAt"])])
data class RentalGroupEntity(
    @PrimaryKey val id: String,
    val startedAt: Long,
    val contractedMinutes: Int,
    val plannedEndAt: Long,
    val status: String,
)

@Entity(tableName = "rental_change_log", indices = [Index(value = ["rentalId", "changedAt"])])
data class RentalChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rentalId: String,
    val changedAt: Long,
    val reason: String,
    val beforeJson: String,
    val afterJson: String,
)

@Entity(
    tableName = "app_logs",
    indices = [Index(value = ["timestamp"])],
)
data class AppLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestamp: Long,
    val level: String,
    val tag: String,
    val message: String,
    val detail: String? = null,
)
