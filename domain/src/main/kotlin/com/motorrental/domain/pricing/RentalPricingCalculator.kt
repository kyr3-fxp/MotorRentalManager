package com.motorrental.domain.pricing

import com.motorrental.domain.model.PricingBreakdown
import com.motorrental.domain.model.RoundingPolicy
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Single source of truth for all motorcycle rental pricing calculations.
 *
 * Mandatory business rules:
 * - Minimum duration: 20 minutes.
 * - Minimum price: $10.000 COP.
 * - Additional minute: $500 COP.
 * - Formula: Total = 10.000 + (additionalMinutes * 500).
 */
@Singleton
class RentalPricingCalculator @Inject constructor() {

    fun validateContractedDuration(contractedMinutes: Int): Boolean =
        contractedMinutes >= MIN_DURATION_MINUTES && contractedMinutes <= MAX_DURATION_MINUTES

    fun calculateInitialAmountCop(contractedMinutes: Int): Long {
        require(contractedMinutes >= MIN_DURATION_MINUTES) {
            "La duración mínima de alquiler es de $MIN_DURATION_MINUTES minutos."
        }
        val extraContractedMinutes = contractedMinutes - MIN_DURATION_MINUTES
        return BASE_PRICE_COP + (extraContractedMinutes.toLong() * EXTRA_MINUTE_PRICE_COP)
    }

    fun calculateExtraMinutes(
        plannedEndAt: Instant,
        returnedAt: Instant,
        policy: RoundingPolicy,
        gracePeriodMinutes: Int = 0,
    ): Int {
        val rawOverdueMillis = returnedAt.toEpochMilli() - plannedEndAt.toEpochMilli()
        if (rawOverdueMillis <= 0L) return 0

        val clampedGraceMinutes = gracePeriodMinutes.coerceIn(0, MAX_GRACE_PERIOD_MINUTES)

        return when (policy) {
            RoundingPolicy.CEIL_MINUTE -> ceilMillisToMinutes(rawOverdueMillis)
            RoundingPolicy.FLOOR_MINUTE -> (rawOverdueMillis / MILLIS_PER_MINUTE).toInt()
            RoundingPolicy.HALF_UP_MINUTE -> {
                val wholeMinutes = rawOverdueMillis / MILLIS_PER_MINUTE
                val remainderMillis = rawOverdueMillis % MILLIS_PER_MINUTE
                if (remainderMillis >= HALF_MINUTE_MILLIS) {
                    (wholeMinutes + 1L).toInt()
                } else {
                    wholeMinutes.toInt()
                }
            }
            RoundingPolicy.GRACE_PERIOD_THEN_CEIL -> {
                val afterGraceMillis = rawOverdueMillis - (clampedGraceMinutes.toLong() * MILLIS_PER_MINUTE)
                if (afterGraceMillis <= 0L) 0 else ceilMillisToMinutes(afterGraceMillis)
            }
        }
    }

    fun calculateBreakdown(
        contractedMinutes: Int,
        plannedEndAt: Instant,
        returnedAt: Instant,
        policy: RoundingPolicy,
        gracePeriodMinutes: Int = 0,
    ): PricingBreakdown {
        val initial = calculateInitialAmountCop(contractedMinutes)
        val extraMinutes = max(
            0,
            calculateExtraMinutes(
                plannedEndAt = plannedEndAt,
                returnedAt = returnedAt,
                policy = policy,
                gracePeriodMinutes = gracePeriodMinutes,
            ),
        )
        val additional = extraMinutes.toLong() * EXTRA_MINUTE_PRICE_COP
        return PricingBreakdown(
            contractedMinutes = contractedMinutes,
            initialAmountCop = initial,
            extraMinutes = extraMinutes,
            additionalAmountCop = additional,
            totalAmountCop = initial + additional,
            roundingPolicy = policy,
            gracePeriodMinutes = gracePeriodMinutes.coerceIn(0, MAX_GRACE_PERIOD_MINUTES),
        )
    }

    fun calculatePlannedEndAt(startedAt: Instant, contractedMinutes: Int): Instant {
        require(contractedMinutes >= MIN_DURATION_MINUTES) {
            "La duración mínima de alquiler es de $MIN_DURATION_MINUTES minutos."
        }
        return startedAt.plusSeconds(contractedMinutes.toLong() * 60L)
    }

    private fun ceilMillisToMinutes(millis: Long): Int =
        ((millis + MILLIS_PER_MINUTE - 1L) / MILLIS_PER_MINUTE).toInt()

    companion object {
        const val MIN_DURATION_MINUTES = 20
        const val MAX_DURATION_MINUTES = 24 * 60
        const val BASE_PRICE_COP = 10_000L
        const val EXTRA_MINUTE_PRICE_COP = 500L
        const val MAX_GRACE_PERIOD_MINUTES = 5
        const val MILLIS_PER_MINUTE = 60_000L
        private const val HALF_MINUTE_MILLIS = 30_000L
    }
}
