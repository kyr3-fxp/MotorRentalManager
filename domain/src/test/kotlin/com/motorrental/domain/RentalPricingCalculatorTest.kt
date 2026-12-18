package com.motorrental.domain

import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.pricing.RentalPricingCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RentalPricingCalculatorTest {

    private val calculator = RentalPricingCalculator()

    @Test
    fun `minimum duration pricing matches exact tariff table`() {
        assertEquals(10_000L, calculator.calculateInitialAmountCop(20))
        assertEquals(10_500L, calculator.calculateInitialAmountCop(21))
        assertEquals(12_500L, calculator.calculateInitialAmountCop(25))
        assertEquals(15_000L, calculator.calculateInitialAmountCop(30))
        assertEquals(20_000L, calculator.calculateInitialAmountCop(40))
        assertEquals(30_000L, calculator.calculateInitialAmountCop(60))
    }

    @Test
    fun `duration below 20 minutes is rejected`() {
        assertFalse(calculator.validateContractedDuration(0))
        assertFalse(calculator.validateContractedDuration(10))
        assertFalse(calculator.validateContractedDuration(19))
        assertTrue(calculator.validateContractedDuration(20))
        assertTrue(calculator.validateContractedDuration(60))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `calculateInitialAmountCop throws for duration below 20 minutes`() {
        calculator.calculateInitialAmountCop(19)
    }

    @Test
    fun `extra minutes calculation uses ceil policy accurately`() {
        val plannedEnd = Instant.parse("2026-12-18T15:20:00Z")
        // Returned on time or early -> 0 extra minutes
        assertEquals(
            0,
            calculator.calculateExtraMinutes(
                plannedEnd,
                plannedEnd.minusSeconds(120),
                RoundingPolicy.CEIL_MINUTE,
            ),
        )
        assertEquals(
            0,
            calculator.calculateExtraMinutes(
                plannedEnd,
                plannedEnd,
                RoundingPolicy.CEIL_MINUTE,
            ),
        )
        // 1 second overdue -> 1 extra minute
        assertEquals(
            1,
            calculator.calculateExtraMinutes(
                plannedEnd,
                plannedEnd.plusSeconds(1),
                RoundingPolicy.CEIL_MINUTE,
            ),
        )
        // Exact 10 minutes overdue -> 10 extra minutes
        assertEquals(
            10,
            calculator.calculateExtraMinutes(
                plannedEnd,
                plannedEnd.plusSeconds(600),
                RoundingPolicy.CEIL_MINUTE,
            ),
        )
    }

    @Test
    fun `extra minutes supports floor half-up and grace period policies`() {
        val plannedEnd = Instant.parse("2026-12-18T15:20:00Z")

        assertEquals(
            0,
            calculator.calculateExtraMinutes(plannedEnd, plannedEnd.plusSeconds(59), RoundingPolicy.FLOOR_MINUTE),
        )
        assertEquals(
            1,
            calculator.calculateExtraMinutes(plannedEnd, plannedEnd.plusSeconds(60), RoundingPolicy.FLOOR_MINUTE),
        )

        assertEquals(
            0,
            calculator.calculateExtraMinutes(plannedEnd, plannedEnd.plusSeconds(29), RoundingPolicy.HALF_UP_MINUTE),
        )
        assertEquals(
            1,
            calculator.calculateExtraMinutes(plannedEnd, plannedEnd.plusSeconds(30), RoundingPolicy.HALF_UP_MINUTE),
        )

        assertEquals(
            0,
            calculator.calculateExtraMinutes(
                plannedEnd,
                plannedEnd.plusSeconds(180),
                RoundingPolicy.GRACE_PERIOD_THEN_CEIL,
                gracePeriodMinutes = 3,
            ),
        )
        assertEquals(
            1,
            calculator.calculateExtraMinutes(
                plannedEnd,
                plannedEnd.plusSeconds(181),
                RoundingPolicy.GRACE_PERIOD_THEN_CEIL,
                gracePeriodMinutes = 3,
            ),
        )
    }

    @Test
    fun `breakdown example 20 min contracted plus 10 min extra equals 15000 COP`() {
        val started = Instant.parse("2026-12-18T15:00:00Z")
        val plannedEnd = calculator.calculatePlannedEndAt(started, 20)
        val returned = plannedEnd.plusSeconds(10 * 60L)

        val breakdown = calculator.calculateBreakdown(
            contractedMinutes = 20,
            plannedEndAt = plannedEnd,
            returnedAt = returned,
            policy = RoundingPolicy.CEIL_MINUTE,
        )

        assertEquals(10_000L, breakdown.initialAmountCop)
        assertEquals(10, breakdown.extraMinutes)
        assertEquals(5_000L, breakdown.additionalAmountCop)
        assertEquals(15_000L, breakdown.totalAmountCop)
    }

    @Test
    fun `midnight crossing calculates planned end and overdue accurately`() {
        val startedBeforeMidnight = Instant.parse("2026-12-19T04:50:00Z") // 23:50 America/Bogota
        val plannedEnd = calculator.calculatePlannedEndAt(startedBeforeMidnight, 30) // 00:20 next day
        val returnedAfterMidnight = plannedEnd.plusSeconds(15 * 60L) // 00:35 next day

        val breakdown = calculator.calculateBreakdown(
            contractedMinutes = 30,
            plannedEndAt = plannedEnd,
            returnedAt = returnedAfterMidnight,
            policy = RoundingPolicy.CEIL_MINUTE,
        )

        assertEquals(15_000L, breakdown.initialAmountCop)
        assertEquals(15, breakdown.extraMinutes)
        assertEquals(7_500L, breakdown.additionalAmountCop)
        assertEquals(22_500L, breakdown.totalAmountCop)
    }
}
