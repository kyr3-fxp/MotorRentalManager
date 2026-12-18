package com.motorrental.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motorrental.core.common.CopFormatter
import com.motorrental.core.common.RentalTimeFormatter
import com.motorrental.core.designsystem.component.ColorDot
import com.motorrental.core.designsystem.component.EmptyStateView
import com.motorrental.core.designsystem.component.SectionHeader
import com.motorrental.core.designsystem.component.StatusPill
import com.motorrental.core.designsystem.component.SurfaceCard
import com.motorrental.core.designsystem.theme.MotorRentalTheme
import com.motorrental.core.ui.displayName
import com.motorrental.core.ui.toVisuals
import com.motorrental.domain.model.Rental
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryRoute(
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var selectedRental by remember { mutableStateOf<Rental?>(null) }
    val ext = MotorRentalTheme.extendedColors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionHeader(
                    title = "Historial de alquileres",
                    subtitle = "Registros finalizados con cobro confirmado",
                )
            }

            item {
                SurfaceCard(
                    containerColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Total en selección",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                            )
                            Text(
                                text = CopFormatter.formatWithCurrency(state.totalRevenueCop),
                                style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.headlineSmall),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${state.rentals.size} alquiler(es)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Text(
                                text = "${state.totalExtraMinutes} min extra",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.filter.query,
                    onValueChange = viewModel::updateQuery,
                    placeholder = { Text("Buscar por moto, color o ID") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(HistoryDatePreset.entries) { preset ->
                        FilterChip(
                            selected = state.datePreset == preset,
                            onClick = {
                                if (preset == HistoryDatePreset.CUSTOM) {
                                    showDatePicker = true
                                } else {
                                    viewModel.selectDatePreset(preset)
                                }
                            },
                            label = {
                                val text = if (preset == HistoryDatePreset.CUSTOM &&
                                    state.datePreset == HistoryDatePreset.CUSTOM &&
                                    state.filter.startDate != null &&
                                    state.filter.endDate != null
                                ) {
                                    "${RentalTimeFormatter.formatShortDate(state.filter.startDate!!)} - ${RentalTimeFormatter.formatShortDate(state.filter.endDate!!)}"
                                } else {
                                    preset.label
                                }
                                Text(text)
                            },
                        )
                    }
                }
            }

            if (state.motorcycles.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = state.filter.motorcycleId == null,
                                onClick = { viewModel.selectMotorcycle(null) },
                                label = { Text("Todas las motos") },
                            )
                        }
                        items(state.motorcycles, key = { it.id }) { moto ->
                            FilterChip(
                                selected = state.filter.motorcycleId == moto.id,
                                onClick = {
                                    viewModel.selectMotorcycle(
                                        if (state.filter.motorcycleId == moto.id) null else moto.id,
                                    )
                                },
                                label = { Text(moto.reference) },
                            )
                        }
                    }
                }
            }

            if (state.rentals.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.History,
                        title = "Sin registros en el historial",
                        description = "Los alquileres aparecerán aquí una vez confirmes su devolución.",
                        actionLabel = if (state.datePreset != HistoryDatePreset.ALL ||
                            state.filter.motorcycleId != null ||
                            state.filter.query.isNotBlank()
                        ) {
                            "Limpiar filtros"
                        } else {
                            null
                        },
                        onAction = viewModel::clearFilters,
                    )
                }
            } else {
                items(state.rentals, key = { it.id }) { rental ->
                    val statusVisuals = rental.status.toVisuals()
                    SurfaceCard(
                        onClick = { selectedRental = rental },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                ColorDot(rental.motorcycleColorHexSnapshot, size = 12.dp)
                                Column {
                                    Text(
                                        text = "${rental.motorcycleReferenceSnapshot} • ${rental.motorcycleColorNameSnapshot}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = RentalTimeFormatter.formatDate(
                                            (rental.returnedAt ?: rental.startedAt).toEpochMilli(),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = CopFormatter.format(rental.totalAmountCop),
                                style = MotorRentalTheme.tabularStyle(
                                    MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                ),
                                color = ext.revenue,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${RentalTimeFormatter.formatTime(rental.startedAt.toEpochMilli())} → ${
                                    rental.returnedAt?.let { RentalTimeFormatter.formatTime(it.toEpochMilli()) } ?: "--:--"
                                } • ${rental.contractedMinutes}m" +
                                    if (rental.extraMinutes > 0) " (+${rental.extraMinutes}m)" else "",
                                style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.bodySmall),
                                color = if (rental.extraMinutes > 0) ext.overdue else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            StatusPill(
                                text = statusVisuals.label,
                                contentColor = statusVisuals.contentColor,
                                containerColor = statusVisuals.containerColor,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val startMillis = pickerState.selectedStartDateMillis
                        val endMillis = pickerState.selectedEndDateMillis ?: startMillis
                        if (startMillis != null && endMillis != null) {
                            val start = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            val end = Instant.ofEpochMilli(endMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            viewModel.setCustomDateRange(start, end)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Aplicar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            },
        ) {
            DateRangePicker(
                state = pickerState,
                modifier = Modifier.height(420.dp),
            )
        }
    }

    selectedRental?.let { rental ->
        RentalReceiptDialog(rental = rental, onDismiss = { selectedRental = null })
    }
}

@Composable
private fun RentalReceiptDialog(
    rental: Rental,
    onDismiss: () -> Unit,
) {
    val ext = MotorRentalTheme.extendedColors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Detalle del alquiler") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ReceiptRow("ID alquiler", rental.id.take(8).uppercase())
                        ReceiptRow("ID moto", rental.motorcycleId.take(8).uppercase())
                        ReceiptRow("Motocicleta", "${rental.motorcycleReferenceSnapshot} (${rental.motorcycleColorNameSnapshot})")
                        ReceiptRow("Fecha", RentalTimeFormatter.formatDate((rental.returnedAt ?: rental.startedAt).toEpochMilli()))
                        ReceiptRow("Inicio", RentalTimeFormatter.formatTimeWithSeconds(rental.startedAt.toEpochMilli()))
                        ReceiptRow("Contratado", "${rental.contractedMinutes} min")
                        ReceiptRow("Fin previsto", RentalTimeFormatter.formatTime(rental.plannedEndAt.toEpochMilli()))
                        ReceiptRow(
                            "Devolución real",
                            rental.returnedAt?.let { RentalTimeFormatter.formatTimeWithSeconds(it.toEpochMilli()) } ?: "-",
                        )
                        ReceiptRow("Tiempo adicional", "${rental.extraMinutes} min")
                        ReceiptRow("Estado final", rental.status.toVisuals().label)
                    }
                }
                HorizontalDivider(color = ext.cardBorder)
                ReceiptRow("Precio inicial", CopFormatter.formatWithCurrency(rental.initialAmountCop))
                ReceiptRow("Importe adicional", CopFormatter.formatWithCurrency(rental.additionalAmountCop))
                ReceiptRow(
                    "Total cobrado",
                    CopFormatter.formatWithCurrency(rental.totalAmountCop),
                    highlight = true,
                )
                rental.roundingPolicyApplied?.let { policy ->
                    Text(
                        text = "Redondeo: ${policy.displayName()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

@Composable
private fun ReceiptRow(label: String, value: String, highlight: Boolean = false) {
    val ext = MotorRentalTheme.extendedColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MotorRentalTheme.tabularStyle(
                if (highlight) {
                    MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                },
            ),
            color = if (highlight) ext.revenue else MaterialTheme.colorScheme.onSurface,
        )
    }
}
