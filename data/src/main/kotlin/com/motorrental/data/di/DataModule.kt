package com.motorrental.data.di

import com.motorrental.core.common.AppLogger
import com.motorrental.core.common.SystemTimeProvider
import com.motorrental.core.common.TimeProvider
import com.motorrental.data.repository.DataStoreSettingsRepository
import com.motorrental.data.repository.RoomAppLogRepository
import com.motorrental.data.repository.RoomMotorcycleRepository
import com.motorrental.data.repository.RoomRentalRepository
import com.motorrental.data.worker.WorkManagerRentalAlertScheduler
import com.motorrental.domain.repository.AppLogRepository
import com.motorrental.domain.repository.MotorcycleRepository
import com.motorrental.domain.repository.RentalAlertScheduler
import com.motorrental.domain.repository.RentalRepository
import com.motorrental.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindingsModule {
    @Binds
    @Singleton
    abstract fun bindMotorcycleRepository(impl: RoomMotorcycleRepository): MotorcycleRepository

    @Binds
    @Singleton
    abstract fun bindRentalRepository(impl: RoomRentalRepository): RentalRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: DataStoreSettingsRepository): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindAppLogRepository(impl: RoomAppLogRepository): AppLogRepository

    @Binds
    @Singleton
    abstract fun bindAppLogger(impl: RoomAppLogRepository): AppLogger

    @Binds
    @Singleton
    abstract fun bindRentalAlertScheduler(impl: WorkManagerRentalAlertScheduler): RentalAlertScheduler
}

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    @Provides
    @Singleton
    fun provideTimeProvider(): TimeProvider = SystemTimeProvider()
}
