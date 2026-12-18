package com.motorrental.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.motorrental.core.database.dao.AppLogDao
import com.motorrental.core.database.dao.MotorcycleDao
import com.motorrental.core.database.dao.RentalDao
import com.motorrental.core.database.entity.AppLogEntity
import com.motorrental.core.database.entity.MotorcycleEntity
import com.motorrental.core.database.entity.RentalEntity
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
    ],
    version = 1,
    exportSchema = false,
)
abstract class MotorRentalDatabase : RoomDatabase() {
    abstract fun motorcycleDao(): MotorcycleDao
    abstract fun rentalDao(): RentalDao
    abstract fun appLogDao(): AppLogDao

    companion object {
        const val DATABASE_NAME = "motor_rental_manager.db"

        /**
         * Partial unique index guaranteeing at SQLite level that one motorcycle
         * cannot have two simultaneous ACTIVE/OVERDUE rentals.
         */
        const val CREATE_ACTIVE_RENTAL_UNIQUE_INDEX =
            "CREATE UNIQUE INDEX IF NOT EXISTS index_rentals_active_motorcycle " +
                "ON rentals(motorcycleId) WHERE status IN ('ACTIVE', 'OVERDUE')"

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
            .build()

    @Provides
    fun provideMotorcycleDao(db: MotorRentalDatabase): MotorcycleDao = db.motorcycleDao()

    @Provides
    fun provideRentalDao(db: MotorRentalDatabase): RentalDao = db.rentalDao()

    @Provides
    fun provideAppLogDao(db: MotorRentalDatabase): AppLogDao = db.appLogDao()
}
