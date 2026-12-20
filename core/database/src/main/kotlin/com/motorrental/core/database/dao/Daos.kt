package com.motorrental.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.motorrental.core.database.entity.AppLogEntity
import com.motorrental.core.database.entity.MotorcycleEntity
import com.motorrental.core.database.entity.RentalEntity
import com.motorrental.core.database.entity.RentalGroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MotorcycleDao {
    @Query("SELECT * FROM motorcycles WHERE isActive = 1 ORDER BY sortOrder ASC, reference ASC")
    fun observeActive(): Flow<List<MotorcycleEntity>>

    @Query("SELECT * FROM motorcycles ORDER BY isActive DESC, sortOrder ASC, reference ASC")
    fun observeAll(): Flow<List<MotorcycleEntity>>

    @Query("SELECT * FROM motorcycles WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<MotorcycleEntity?>

    @Query("SELECT * FROM motorcycles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MotorcycleEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: MotorcycleEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<MotorcycleEntity>)

    @Update
    suspend fun update(entity: MotorcycleEntity): Int

    @Query("UPDATE motorcycles SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, updatedAt: Long): Int

    @Query("UPDATE motorcycles SET isActive = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun deactivate(id: String, updatedAt: Long): Int
}

@Dao
interface RentalDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGroup(group: RentalGroupEntity)

    @Query("UPDATE rental_groups SET status = :status WHERE id = :groupId")
    suspend fun updateGroupStatus(groupId: String, status: String): Int

    @Query("SELECT * FROM rentals WHERE status IN ('ACTIVE', 'OVERDUE') ORDER BY plannedEndAt ASC")
    fun observeActive(): Flow<List<RentalEntity>>

    @Query("SELECT * FROM rentals WHERE status = 'COMPLETED' ORDER BY returnedAt DESC, startedAt DESC")
    fun observeCompleted(): Flow<List<RentalEntity>>

    @Query("SELECT * FROM rentals ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<RentalEntity>>

    @Query("SELECT * FROM rentals WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<RentalEntity?>

    @Query("SELECT * FROM rentals WHERE motorcycleId = :motorcycleId ORDER BY startedAt DESC")
    fun observeForMotorcycle(motorcycleId: String): Flow<List<RentalEntity>>

    @Query("SELECT * FROM rentals WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RentalEntity?

    @Query(
        "SELECT * FROM rentals WHERE motorcycleId = :motorcycleId " +
            "AND status IN ('ACTIVE', 'OVERDUE') LIMIT 1",
    )
    suspend fun getActiveForMotorcycle(motorcycleId: String): RentalEntity?

    @Query("SELECT * FROM rentals WHERE groupId = :groupId AND status IN ('ACTIVE', 'OVERDUE') LIMIT 1")
    suspend fun getActiveForGroup(groupId: String): RentalEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: RentalEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<RentalEntity>)

    @Query(
        "UPDATE rentals SET " +
            "returnedAt = :returnedAt, " +
            "extraMinutes = :extraMinutes, " +
            "additionalAmountCop = :additionalAmountCop, " +
            "surchargeCollected = :surchargeCollected, " +
            "totalAmountCop = :totalAmountCop, " +
            "roundingPolicyApplied = :roundingPolicyApplied, " +
            "status = 'COMPLETED' " +
            "WHERE id = :rentalId AND status IN ('ACTIVE', 'OVERDUE')",
    )
    suspend fun completeRental(
        rentalId: String,
        returnedAt: Long,
        extraMinutes: Int,
        additionalAmountCop: Long,
        surchargeCollected: Boolean,
        totalAmountCop: Long,
        roundingPolicyApplied: String,
    ): Int

    @Query(
        "UPDATE rentals SET status = 'OVERDUE' " +
            "WHERE status = 'ACTIVE' AND plannedEndAt <= :nowMillis",
    )
    suspend fun markOverdue(nowMillis: Long): Int
}

@Dao
interface AppLogDao {
    @Query("SELECT * FROM app_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<AppLogEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: AppLogEntity)

    @Query("DELETE FROM app_logs WHERE id NOT IN (SELECT id FROM app_logs ORDER BY timestamp DESC LIMIT 500)")
    suspend fun trimOldLogs()

    @Query("DELETE FROM app_logs")
    suspend fun clearAll()
}
