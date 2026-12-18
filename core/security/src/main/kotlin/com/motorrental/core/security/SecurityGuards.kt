package com.motorrental.core.security

/**
 * Sanitizes and validates operator inputs before persistence or business operations.
 */
object InputValidator {
    private const val MAX_REFERENCE_LENGTH = 40
    private const val MAX_COLOR_NAME_LENGTH = 24
    private const val MAX_OPTIONAL_TEXT_LENGTH = 48
    private const val MAX_PLATE_LENGTH = 16
    private const val MAX_BUSINESS_NAME_LENGTH = 60
    private val CONTROL_CHARS = Regex("[\\p{Cntrl}]")

    fun sanitizeText(raw: String?, maxLength: Int): String {
        if (raw.isNullOrBlank()) return ""
        return raw.replace(CONTROL_CHARS, "")
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(maxLength)
    }

    fun sanitizeReference(raw: String): String = sanitizeText(raw, MAX_REFERENCE_LENGTH)

    fun sanitizeColorName(raw: String): String = sanitizeText(raw, MAX_COLOR_NAME_LENGTH)

    fun sanitizeOptionalText(raw: String?): String? =
        sanitizeText(raw, MAX_OPTIONAL_TEXT_LENGTH).ifBlank { null }

    fun sanitizePlate(raw: String?): String? =
        sanitizeText(raw, MAX_PLATE_LENGTH).uppercase().ifBlank { null }

    fun sanitizeBusinessName(raw: String): String =
        sanitizeText(raw, MAX_BUSINESS_NAME_LENGTH).ifBlank { "Motor Rental Manager" }

    fun isSafeImageUri(uri: String?): Boolean {
        if (uri.isNullOrBlank()) return true
        val lower = uri.trim().lowercase()
        return lower.startsWith("content://") || lower.startsWith("file://") || lower.startsWith("https://")
    }
}

/**
 * Detects suspicious backward or huge forward wall-clock jumps against a monotonic anchor.
 */
class ClockIntegrityGuard(
    private val maxAllowedDriftMillis: Long = 120_000L,
) {
    data class DriftCheckResult(
        val isSuspicious: Boolean,
        val driftMillis: Long,
    )

    fun checkDrift(
        anchorWallMillis: Long,
        anchorMonotonicMillis: Long,
        currentWallMillis: Long,
        currentMonotonicMillis: Long,
    ): DriftCheckResult {
        if (currentMonotonicMillis < anchorMonotonicMillis) {
            // Device rebooted; monotonic clock reset cannot prove drift.
            return DriftCheckResult(isSuspicious = false, driftMillis = 0L)
        }
        val expectedWallMillis = anchorWallMillis + (currentMonotonicMillis - anchorMonotonicMillis)
        val drift = currentWallMillis - expectedWallMillis
        return DriftCheckResult(
            isSuspicious = kotlin.math.abs(drift) > maxAllowedDriftMillis,
            driftMillis = drift,
        )
    }
}
