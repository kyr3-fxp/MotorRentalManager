package com.motorrental.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.motorrental.core.database.dao.AppLogDao
import com.motorrental.core.database.dao.MotorcycleDao
import com.motorrental.core.database.dao.RentalDao
import com.motorrental.core.database.entity.AppLogEntity
import com.motorrental.core.database.entity.MotorcycleEntity
import com.motorrental.core.database.entity.RentalEntity
import com.motorrental.core.database.entity.RentalGroupEntity
import com.motorrental.core.database.entity.RentalChangeEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        MotorcycleEntity::class,
        RentalEntity::class,
        AppLogEntity::class,
        RentalGroupEntity::class,
        RentalChangeEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class MotorRentalDatabase : RoomDatabase() {
    abstract fun motorcycleDao(): MotorcycleDao
    abstract fun rentalDao(): RentalDao
    abstract fun appLogDao(): AppLogDao

    companion object {
        const val DATABASE_NAME = "motor_rental_manager.db"
        const val CREATE_ACTIVE_RENTAL_UNIQUE_INDEX =
            "CREATE UNIQUE INDEX IF NOT EXISTS index_rentals_active_motorcycle " +
                "ON rentals(motorcycleId) WHERE status IN ('ACTIVE', 'OVERDUE')"

        val MIGRATION_1_2 = Migration(1, 2) { db ->
            db.execSQL("ALTER TABLE rentals ADD COLUMN surchargeCollected INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE rentals SET surchargeCollected = CASE WHEN additionalAmountCop > 0 THEN 1 ELSE 0 END")
            db.execSQL("ALTER TABLE rentals ADD COLUMN groupId TEXT")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rentals_groupId ON rentals(groupId)")
            db.execSQL("CREATE TABLE IF NOT EXISTS rental_groups (id TEXT NOT NULL PRIMARY KEY, startedAt INTEGER NOT NULL, contractedMinutes INTEGER NOT NULL, plannedEndAt INTEGER NOT NULL, status TEXT NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rental_groups_startedAt ON rental_groups(startedAt)")
            db.execSQL("CREATE TABLE IF NOT EXISTS rental_change_log (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, rentalId TEXT NOT NULL, changedAt INTEGER NOT NULL, reason TEXT NOT NULL, beforeJson TEXT NOT NULL, afterJson TEXT NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_rental_change_log_rentalId_changedAt ON rental_change_log(rentalId, changedAt)")
        }
        val CALLBACK = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL(CREATE_ACTIVE_RENTAL_UNIQUE_INDEX)
            }

            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.execSQL(CREATE_ACTIVE_RENTAL_UNIQUE_INDEX)
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MotorRentalDatabase =
        Room.databaseBuilder(
            context,
            MotorRentalDatabase::class.java,
            MotorRentalDatabase.DATABASE_NAME,
        )
            .addCallback(MotorRentalDatabase.CALLBACK)
            .addMigrations(MotorRentalDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun provideMotorcycleDao(db: MotorRentalDatabase): MotorcycleDao = db.motorcycleDao()

    @Provides
    fun provideRentalDao(db: MotorRentalDatabase): RentalDao = db.rentalDao()

    @Provides
    fun provideAppLogDao(db: MotorRentalDatabase): AppLogDao = db.appLogDao()
}
