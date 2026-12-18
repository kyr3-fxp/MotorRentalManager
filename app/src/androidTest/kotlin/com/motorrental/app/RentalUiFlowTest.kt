package com.motorrental.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.motorrental.core.designsystem.theme.MotorRentalAppTheme
import com.motorrental.core.ui.ReturnConfirmationDialog
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.DashboardSnapshot
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleDashboardItem
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.PricingBreakdown
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import com.motorrental.domain.model.ReturnSummary
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.feature.dashboard.DashboardScreen
import com.motorrental.feature.dashboard.DashboardUiState
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class RentalUiFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dashboardShowsOverdueAlertAndKeepsMotorcycleOccupied() {
        val now = Instant.parse("2026-12-18T15:35:00Z")
        val moto = Motorcycle(
            id = "m1",
            reference = "Naranja 7",
            colorName = "Naranja",
            colorHex = 0xFFEA580C,
            status = MotorcycleStatus.RENTED,
            createdAt = now.minusSeconds(3600),
            updatedAt = now.minusSeconds(3600),
        )
        val rental = Rental(
            id = "r1",
            motorcycleId = "m1",
            motorcycleReferenceSnapshot = "Naranja 7",
            motorcycleColorNameSnapshot = "Naranja",
            motorcycleColorHexSnapshot = 0xFFEA580C,
            startedAt = now.minusSeconds(30 * 60L),
            contractedMinutes = 20,
            plannedEndAt = now.minusSeconds(10 * 60L),
            initialAmountCop = 10_000L,
            totalAmountCop = 10_000L,
            status = RentalStatus.OVERDUE,
        )
        val state = DashboardUiState(
            isLoading = false,
            now = now,
            settings = AppSettings(),
            snapshot = DashboardSnapshot(
                items = listOf(MotorcycleDashboardItem(moto, rental)),
                totalMotorcycles = 1,
                availableCount = 0,
                rentedCount = 1,
                maintenanceCount = 0,
                outOfServiceCount = 0,
                overdueCount = 1,
                todayCompletedRevenueCop = 0L,
                todayCompletedRentalsCount = 0,
                todayStartedRentalsCount = 1,
            ),
        )

        composeRule.setContent {
            MotorRentalAppTheme {
                DashboardScreen(
                    state = state,
                    onSelectFilter = {},
                    onStartRental = {},
                    onOpenActiveRental = {},
                    onOpenMotorcycleDetail = {},
                    onOpenFleet = {},
                    estimateTotalCop = { 15_000L },
                )
            }
        }

        composeRule.onNodeWithText("1 alquiler(es) vencido(s)").assertIsDisplayed()
        composeRule.onNodeWithText("Naranja 7").assertIsDisplayed()
        composeRule.onNodeWithText("DEVOLVER AHORA").assertIsDisplayed()
        composeRule.onNodeWithText("INICIAR ALQUILER").assertIsDisplayed()
    }

    @Test
    fun returnConfirmationDialogDisplaysExactOvertimeTotal() {
        val started = Instant.parse("2026-12-18T15:00:00Z")
        val planned = started.plusSeconds(20 * 60L)
        val returned = planned.plusSeconds(10 * 60L)
        val rental = Rental(
            id = "r1",
            motorcycleId = "m1",
            motorcycleReferenceSnapshot = "Negra 1",
            motorcycleColorNameSnapshot = "Negra",
            motorcycleColorHexSnapshot = 0xFF1F2937,
            startedAt = started,
            contractedMinutes = 20,
            plannedEndAt = planned,
            initialAmountCop = 10_000L,
            totalAmountCop = 10_000L,
            status = RentalStatus.OVERDUE,
        )
        val summary = ReturnSummary(
            rental = rental,
            returnedAt = returned,
            overdueMillis = 10 * 60_000L,
            pricing = PricingBreakdown(
                contractedMinutes = 20,
                initialAmountCop = 10_000L,
                extraMinutes = 10,
                additionalAmountCop = 5_000L,
                totalAmountCop = 15_000L,
                roundingPolicy = RoundingPolicy.CEIL_MINUTE,
                gracePeriodMinutes = 0,
            ),
        )

        composeRule.setContent {
            MotorRentalAppTheme {
                ReturnConfirmationDialog(
                    summary = summary,
                    isSubmitting = false,
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Confirmar devolución").assertIsDisplayed()
        composeRule.onNodeWithText("10 min").assertIsDisplayed()
        composeRule.onNodeWithText("CONFIRMAR Y LIBERAR").assertIsDisplayed()
    }
}
