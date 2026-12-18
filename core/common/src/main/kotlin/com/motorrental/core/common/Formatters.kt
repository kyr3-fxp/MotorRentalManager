package com.motorrental.core.common

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object CopFormatter {
    private val colombianLocale: Locale = Locale.forLanguageTag("es-CO")

    fun format(amountCop: Long): String {
        val formatter = NumberFormat.getIntegerInstance(colombianLocale)
        return "$${formatter.format(amountCop)}"
    }

    fun formatWithCurrency(amountCop: Long): String = "${format(amountCop)} COP"
}

object RentalTimeFormatter {
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val timeWithSecondsFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM", Locale.forLanguageTag("es-CO"))

    fun formatTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalTime().format(timeFormatter)

    fun formatTimeWithSeconds(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalTime().format(timeWithSecondsFormatter)

    fun formatDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate().format(dateFormatter)

    fun formatDate(date: LocalDate): String = date.format(dateFormatter)

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    /**
     * Formats signed milliseconds as MM:SS or HH:MM:SS.
     * Negative values are prefixed with '+' to indicate overdue time elapsed.
     */
    fun formatCountdown(remainingMillis: Long): String {
        val isOverdue = remainingMillis < 0L
        val totalSeconds = abs(remainingMillis) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val body = if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
        return if (isOverdue) "+$body" else body
    }

    fun formatDurationMinutes(minutes: Int): String {
        if (minutes <= 0) return "0 min"
        val hours = minutes / 60
        val rem = minutes % 60
        return when {
            hours == 0 -> "$rem min"
            rem == 0 -> "${hours}h"
            else -> "${hours}h ${rem}m"
        }
    }
}
