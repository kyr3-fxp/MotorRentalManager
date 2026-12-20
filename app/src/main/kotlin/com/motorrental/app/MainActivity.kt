package com.motorrental.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.motorrental.core.designsystem.theme.MotorRentalAppTheme
import com.motorrental.core.navigation.AppRoute
import com.motorrental.domain.model.ThemeMode
import com.motorrental.domain.usecase.ObserveSettingsUseCase
import com.motorrental.feature.dashboard.DashboardRoute
import com.motorrental.feature.history.HistoryRoute
import com.motorrental.feature.motorcycles.MotorcycleDetailRoute
import com.motorrental.feature.motorcycles.MotorcyclesRoute
import com.motorrental.feature.rentals.ActiveRentalRoute
import com.motorrental.feature.rentals.StartRentalRoute
import com.motorrental.feature.rentals.RentalGroupRoute
import com.motorrental.feature.reports.ReportsRoute
import com.motorrental.feature.settings.SettingsRoute
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

private data class TopLevelDestination(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(AppRoute.Dashboard, "Panel", Icons.Rounded.Dashboard),
    TopLevelDestination(AppRoute.Motorcycles, "Flota", Icons.Rounded.TwoWheeler),
    TopLevelDestination(AppRoute.History, "Historial", Icons.Rounded.History),
    TopLevelDestination(AppRoute.Reports, "Reportes", Icons.Rounded.Assessment),
    TopLevelDestination(AppRoute.Settings, "Ajustes", Icons.Rounded.Settings),
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var observeSettingsUseCase: ObserveSettingsUseCase

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by observeSettingsUseCase().collectAsStateWithLifecycle(
                initialValue = com.motorrental.domain.model.AppSettings(),
            )
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            MotorRentalAppTheme(darkTheme = darkTheme) {
                MotorRentalApp()
            }
        }
    }
}

@Composable
fun MotorRentalApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val isTopLevel = TopLevelDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.hasRoute(dest.route::class) } == true
    }

    fun navigateTopLevel(route: AppRoute) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (isTopLevel && !useNavRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(dest.route::class)
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isTopLevel && useNavRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(dest.route::class)
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoute.Dashboard,
                    modifier = Modifier.weight(1f),
                ) {
                    composable<AppRoute.Dashboard> {
                        DashboardRoute(
                            onStartRental = { motoId ->
                                navController.navigate(AppRoute.StartRental(preselectedMotorcycleId = motoId))
                            },
                            onOpenActiveRental = { rentalId ->
                                navController.navigate(AppRoute.ActiveRental(rentalId = rentalId))
                            },
                            onOpenMotorcycleDetail = { motoId ->
                                navController.navigate(AppRoute.MotorcycleDetail(motorcycleId = motoId))
                            },
                            onOpenFleet = { navigateTopLevel(AppRoute.Motorcycles) },
                        )
                    }

                    composable<AppRoute.Motorcycles> {
                        MotorcyclesRoute(
                            onOpenDetail = { motoId ->
                                navController.navigate(AppRoute.MotorcycleDetail(motorcycleId = motoId))
                            },
                            onStartRental = { motoId ->
                                navController.navigate(AppRoute.StartRental(preselectedMotorcycleId = motoId))
                            },
                        )
                    }

                    composable<AppRoute.History> {
                        HistoryRoute()
                    }

                    composable<AppRoute.Reports> {
                        ReportsRoute()
                    }

                    composable<AppRoute.Settings> {
                        SettingsRoute()
                    }

                    composable<AppRoute.StartRental> {
                        StartRentalRoute(
                            onBack = { navController.popBackStack() },
                            onRentalStarted = { rentalId ->
                                navController.navigate(AppRoute.ActiveRental(rentalId = rentalId)) {
                                    popUpTo<AppRoute.StartRental> { inclusive = true }
                                }
                            },
                            onRentalGroupStarted = { groupId ->
                                navController.navigate(AppRoute.RentalGroup(groupId)) {
                                    popUpTo<AppRoute.StartRental> { inclusive = true }
                                }
                            },
                            onGoToFleet = {
                                navController.popBackStack()
                                navigateTopLevel(AppRoute.Motorcycles)
                            },
                        )
                    }

                    composable<AppRoute.RentalGroup> { entry ->
                        val route = entry.toRoute<AppRoute.RentalGroup>()
                        RentalGroupRoute(groupId = route.groupId, onBack = { navController.popBackStack() })
                    }

                    composable<AppRoute.ActiveRental> {
                        ActiveRentalRoute(
                            onBack = { navController.popBackStack() },
                            onOpenGroup = { groupId -> navController.navigate(AppRoute.RentalGroup(groupId)) },
                            onReturned = {
                                navController.popBackStack(AppRoute.Dashboard, inclusive = false)
                            },
                        )
                    }

                    composable<AppRoute.MotorcycleDetail> {
                        MotorcycleDetailRoute(
                            onBack = { navController.popBackStack() },
                            onStartRental = { motoId ->
                                navController.navigate(AppRoute.StartRental(preselectedMotorcycleId = motoId))
                            },
                            onOpenActiveRental = { rentalId ->
                                navController.navigate(AppRoute.ActiveRental(rentalId = rentalId))
                            },
                        )
                    }
                }
            }
        }
    }
}
