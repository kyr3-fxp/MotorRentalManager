package com.motorrental.feature.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motorrental.core.common.CopFormatter
import com.motorrental.core.common.RentalTimeFormatter
import com.motorrental.core.designsystem.component.ColorDot
import com.motorrental.core.designsystem.component.EmptyStateView
import com.motorrental.core.designsystem.component.KpiMetricCard
import com.motorrental.core.designsystem.component.SectionHeader
import com.motorrental.core.designsystem.component.StatusPill
import com.motorrental.core.designsystem.component.SurfaceCard
import com.motorrental.core.designsystem.R
import com.motorrental.core.designsystem.theme.MotorRentalTheme
import com.motorrental.core.ui.MotorcycleThumbnail
import com.motorrental.core.ui.toVisuals
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.MotorcycleDashboardItem
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import java.time.Instant

@Composable
fun DashboardRoute(
    onStartRental: (preselectedMotorcycleId: String?) -> Unit,
    onOpenActiveRental: (rentalId: String) -> Unit,
    onOpenMotorcycleDetail: (motorcycleId: String) -> Unit,
    onOpenFleet: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DashboardScreen(
        state = state,
        onSelectFilter = viewModel::selectFilter,
        onStartRental = onStartRental,
        onOpenActiveRental = onOpenActiveRental,
        onOpenMotorcycleDetail = onOpenMotorcycleDetail,
        onOpenFleet = onOpenFleet,
        estimateTotalCop = { rental ->
            viewModel.calculateLiveEstimatedTotalCop(rental, state.now, state.settings)
        },
        modifier = modifier,
    )
}

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onSelectFilter: (DashboardFilter) -> Unit,
    onStartRental: (String?) -> Unit,
    onOpenActiveRental: (String) -> Unit,
    onOpenMotorcycleDetail: (String) -> Unit,
    onOpenFleet: () -> Unit,
    estimateTotalCop: (Rental) -> Long,
    modifier: Modifier = Modifier,
) {
    val ext = MotorRentalTheme.extendedColors
    val snapshot = state.snapshot
    var showRevenue by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onStartRental(null) },
                icon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                text = { Text("INICIAR ALQUILER", fontWeight = FontWeight.Bold) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 280.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 96.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        color = androidx.compose.ui.graphics.Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ext.cardBorder),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.logo_motorcycle),
                            contentDescription = "Logotipo de motocicleta",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .width(84.dp)
                                .height(54.dp)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.settings.businessName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Panel operativo en tiempo real",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ext.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = RentalTimeFormatter.formatTimeWithSeconds(state.now.toEpochMilli()),
                                style = MotorRentalTheme.tabularStyle(
                                    MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Overdue alert banner
            if (snapshot.overdueCount > 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    OverdueAlertBanner(
                        overdueCount = snapshot.overdueCount,
                        onClick = { onSelectFilter(DashboardFilter.OVERDUE) },
                    )
                }
            }

            // Revenue Hero KPI
            item(span = { GridItemSpan(maxLineSpan) }) {
                SurfaceCard(
                    containerColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ganancias del día",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (showRevenue) CopFormatter.formatWithCurrency(snapshot.todayCompletedRevenueCop) else "••••••••",
                                style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.displaySmall),
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${snapshot.todayCompletedRentalsCount} finalizado(s) • ${snapshot.todayStartedRentalsCount} iniciado(s) hoy",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.76f),
                            )
                        }
                        IconButton(onClick = { showRevenue = !showRevenue }) {
                            Icon(if (showRevenue) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = if (showRevenue) "Ocultar ganancias" else "Mostrar ganancias", tint = MaterialTheme.colorScheme.onPrimary)
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachMoney,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }

            // KPI Metrics Row
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiMetricCard(
                        label = "Total flota",
                        value = snapshot.totalMotorcycles.toString(),
                        icon = Icons.Rounded.TwoWheeler,
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        accentContainer = MaterialTheme.colorScheme.surfaceVariant,
                        onClick = { onSelectFilter(DashboardFilter.ALL) },
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        label = "Disponibles",
                        value = snapshot.availableCount.toString(),
                        icon = Icons.Rounded.CheckCircle,
                        accentColor = ext.available,
                        accentContainer = ext.availableContainer,
                        onClick = { onSelectFilter(DashboardFilter.AVAILABLE) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiMetricCard(
                        label = "Alquiladas",
                        value = snapshot.rentedCount.toString(),
                        icon = Icons.Rounded.Timer,
                        accentColor = ext.rented,
                        accentContainer = ext.rentedContainer,
                        onClick = { onSelectFilter(DashboardFilter.RENTED) },
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        label = "Vencidos",
                        value = snapshot.overdueCount.toString(),
                        icon = Icons.Rounded.WarningAmber,
                        accentColor = ext.overdue,
                        accentContainer = ext.overdueContainer,
                        onClick = { onSelectFilter(DashboardFilter.OVERDUE) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Filter header & chips
            item(span = { GridItemSpan(maxLineSpan) }) {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader(
                    title = "Motocicletas",
                    subtitle = "${state.filteredItems.size} mostradas de ${snapshot.totalMotorcycles}",
                    trailing = {
                        OutlinedButton(
                            onClick = onOpenFleet,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Flota")
                        }
                    },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DashboardFilter.entries) { filter ->
                        val selected = filter == state.selectedFilter
                        val count = when (filter) {
                            DashboardFilter.ALL -> snapshot.totalMotorcycles
                            DashboardFilter.AVAILABLE -> snapshot.availableCount
                            DashboardFilter.RENTED -> snapshot.rentedCount
                            DashboardFilter.OVERDUE -> snapshot.overdueCount
                            DashboardFilter.MAINTENANCE -> snapshot.maintenanceCount + snapshot.outOfServiceCount
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectFilter(filter) },
                            label = { Text("${filter.label} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (filter == DashboardFilter.OVERDUE) {
                                    ext.overdueContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                selectedLabelColor = if (filter == DashboardFilter.OVERDUE) {
                                    ext.overdue
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                },
                            ),
                        )
                    }
                }
            }

            // Fleet cards or empty states
            if (snapshot.totalMotorcycles == 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateView(
                        icon = Icons.Rounded.TwoWheeler,
                        title = "Aún no tienes motocicletas registradas",
                        description = "Agrega tus motos una por una o usa la carga rápida por lote en el módulo de Flota para empezar a alquilar.",
                        actionLabel = "Registrar motocicletas",
                        onAction = onOpenFleet,
                    )
                }
            } else if (state.filteredItems.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyStateView(
                        icon = Icons.Rounded.TwoWheeler,
                        title = "Sin motocicletas en este filtro",
                        description = "Cambia el filtro superior para ver el resto de tu flota.",
                        actionLabel = "Ver todas",
                        onAction = { onSelectFilter(DashboardFilter.ALL) },
                    )
                }
            } else {
                items(
                    items = state.filteredItems,
                    key = { it.motorcycle.id },
                ) { item ->
                    DashboardMotorcycleCard(
                        item = item,
                        now = state.now,
                        estimatedTotalCop = item.activeRental?.let(estimateTotalCop),
                        onRent = { onStartRental(item.motorcycle.id) },
                        onOpenActiveRental = { item.activeRental?.let { r -> onOpenActiveRental(r.id) } },
                        onOpenDetail = { onOpenMotorcycleDetail(item.motorcycle.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun OverdueAlertBanner(
    overdueCount: Int,
    onClick: () -> Unit,
) {
    val ext = MotorRentalTheme.extendedColors
    val infiniteTransition = rememberInfiniteTransition(label = "overduePulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )
    SurfaceCard(
        onClick = onClick,
        containerColor = ext.overdueContainer,
        borderColor = ext.overdue.copy(alpha = 0.5f),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(ext.overdue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$overdueCount alquiler(es) vencido(s)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ext.overdue,
                )
                Text(
                    text = "La moto sigue ocupada hasta confirmar devolución manual.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun DashboardMotorcycleCard(
    item: MotorcycleDashboardItem,
    now: Instant,
    estimatedTotalCop: Long?,
    onRent: () -> Unit,
    onOpenActiveRental: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val moto = item.motorcycle
    val rental = item.activeRental
    val isOverdue = rental?.effectiveStatus(now) == RentalStatus.OVERDUE
    val visuals = moto.status.toVisuals(isOverdue = isOverdue)
    val ext = MotorRentalTheme.extendedColors
    val borderColor by animateColorAsState(
        targetValue = when {
            isOverdue -> ext.overdue
            rental != null -> ext.rented.copy(alpha = 0.45f)
            else -> ext.cardBorder
        },
        animationSpec = tween(250),
        label = "motoBorder",
    )

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = borderColor,
        onClick = {
            if (rental != null) onOpenActiveRental() else onOpenDetail()
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MotorcycleThumbnail(
                imageUri = moto.imageUri,
                colorHex = moto.colorHex,
                contentDescription = moto.reference,
                size = 44.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = moto.reference,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ColorDot(colorHex = moto.colorHex, size = 10.dp)
                    Text(
                        text = buildString {
                            append(moto.colorName)
                            if (!moto.plate.isNullOrBlank()) append(" • ${moto.plate}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            StatusPill(
                text = visuals.label,
                contentColor = visuals.contentColor,
                containerColor = visuals.containerColor,
            )
        }

        AnimatedVisibility(
            visible = rental != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            if (rental != null) {
                val remaining = rental.remainingMillis(now)
                Column(modifier = Modifier.padding(top = 14.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isOverdue) ext.overdueContainer else ext.rentedContainer.copy(alpha = 0.55f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = if (isOverdue) "TIEMPO EXCEDIDO" else "TIEMPO RESTANTE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverdue) ext.overdue else ext.rented,
                                )
                                Text(
                                    text = RentalTimeFormatter.formatCountdown(remaining),
                                    style = MotorRentalTheme.tabularStyle(
                                        MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    ),
                                    color = if (isOverdue) ext.overdue else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${RentalTimeFormatter.formatTime(rental.startedAt.toEpochMilli())} → ${RentalTimeFormatter.formatTime(rental.plannedEndAt.toEpochMilli())}",
                                    style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.labelMedium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (estimatedTotalCop != null) {
                                    Text(
                                        text = "Est. ${CopFormatter.format(estimatedTotalCop)}",
                                        style = MotorRentalTheme.tabularStyle(
                                            MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        ),
                                        color = if (isOverdue) ext.overdue else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                rental != null -> {
                    Button(
                        onClick = onOpenActiveRental,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOverdue) ext.overdue else ext.rented,
                            contentColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Text(if (isOverdue) "DEVOLVER AHORA" else "VER / DEVOLVER")
                    }
                }
                moto.status == MotorcycleStatus.AVAILABLE -> {
                    Button(
                        onClick = onRent,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.available,
                            contentColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Alquilar")
                    }
                    OutlinedButton(
                        onClick = onOpenDetail,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Detalle")
                    }
                }
                else -> {
                    OutlinedButton(
                        onClick = onOpenDetail,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Gestionar estado")
                    }
                }
            }
        }
    }
}
