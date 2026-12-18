package com.motorrental.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Abstraction over system time so domain logic and tests remain deterministic.
 */
interface TimeProvider {
    fun nowInstant(): Instant
    fun nowMillis(): Long = nowInstant().toEpochMilli()
    fun zoneId(): ZoneId = ZoneId.systemDefault()
    fun today(): LocalDate = nowInstant().atZone(zoneId()).toLocalDate()
}

class SystemTimeProvider(
    private val zone: ZoneId = ZoneId.systemDefault(),
) : TimeProvider {
    override fun nowInstant(): Instant = Instant.now()
    override fun zoneId(): ZoneId = zone
}

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val error: AppError) : AppResult<Nothing>
}

sealed class AppError(open val message: String, open val cause: Throwable? = null) {
    data class Validation(override val message: String) : AppError(message)
    data class Conflict(override val message: String) : AppError(message)
    data class NotFound(override val message: String) : AppError(message)
    data class Persistence(
        override val message: String,
        override val cause: Throwable? = null,
    ) : AppError(message, cause)
}

enum class LogLevel { INFO, WARN, ERROR }

interface AppLogger {
    suspend fun log(level: LogLevel, tag: String, message: String, detail: String? = null)
    suspend fun info(tag: String, message: String, detail: String? = null) =
        log(LogLevel.INFO, tag, message, detail)
    suspend fun warn(tag: String, message: String, detail: String? = null) =
        log(LogLevel.WARN, tag, message, detail)
    suspend fun error(tag: String, message: String, detail: String? = null) =
        log(LogLevel.ERROR, tag, message, detail)
}

data class CoroutineDispatchers(
    val io: kotlinx.coroutines.CoroutineDispatcher,
    val default: kotlinx.coroutines.CoroutineDispatcher,
    val main: kotlinx.coroutines.CoroutineDispatcher,
)
