package com.motorrental.feature.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motorrental.core.common.CopFormatter
import com.motorrental.core.common.RentalTimeFormatter
import com.motorrental.core.designsystem.component.ColorDot
import com.motorrental.core.designsystem.component.EmptyStateView
import com.motorrental.core.designsystem.component.KpiMetricCard
import com.motorrental.core.designsystem.component.SectionHeader
import com.motorrental.core.designsystem.component.SurfaceCard
import com.motorrental.core.designsystem.theme.MotorRentalTheme
import com.motorrental.core.ui.toVisuals
import com.motorrental.domain.model.DailyRevenuePoint
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.ReportPeriod
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZoneId
import kotlinx.coroutines.launch
import android.content.Intent
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsRoute(
    modifier: Modifier = Modifier,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val stats by viewModel.uiState.collectAsStateWithLifecycle()
    val allRentals by viewModel.allRentals.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var allHistory by remember { mutableStateOf(false) }
    var pendingBytes by remember { mutableStateOf<ByteArray?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    fun save(uri: android.net.Uri?) {
        if (uri != null) scope.launch {
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(pendingBytes ?: byteArrayOf()) } }
                .onFailure { snackbar.showSnackbar("No se pudo guardar el archivo: ${it.message}") }
        }
    }
    val csvSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), ::save)
    val xlsxSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), ::save)
    val pdfSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf"), ::save)
    val zone = remember { ZoneId.systemDefault() }
    fun makeExport(kind: String): Pair<ByteArray, String> {
        val selected = if (allHistory) allRentals.sortedBy { it.startedAt }
        else ReportFileGenerator.filterByStartDate(allRentals, stats.startDate, stats.endDate, zone)
        val bytes = when (kind) {
            "csv" -> ReportFileGenerator.csv(selected, zone)
            "xlsx" -> ReportFileGenerator.xlsx(selected, zone)
            else -> ReportFileGenerator.pdf(selected, zone)
        }
        val base = if (allHistory) "historial_completo" else "reporte_${stats.startDate}_${stats.endDate}"
        return bytes to "$base.$kind"
    }
    fun export(kind: String) {
        val (bytes, name) = makeExport(kind)
        pendingBytes = bytes
        when (kind) {
            "csv" -> csvSaver.launch(name)
            "xlsx" -> xlsxSaver.launch(name)
            else -> pdfSaver.launch(name)
        }
    }
    fun share(kind: String) {
        runCatching {
            val (bytes, name) = makeExport(kind)
            val directory = File(context.cacheDir, "reports").apply { mkdirs() }
            val file = File(directory, name).apply { writeBytes(bytes) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val mime = when (kind) {
                "csv" -> "text/csv"
                "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                else -> "application/pdf"
            }
            context.startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                "Compartir reporte",
            ))
        }.onFailure { scope.launch { snackbar.showSnackbar("No se pudo compartir el archivo: ${it.message}") } }
    }
    val ext = MotorRentalTheme.extendedColors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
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
                    title = "Reportes y estadísticas",
                    subtitle = "Ingresos reales de alquileres finalizados",
                )
            }

            if (stats.activeRentalsCount > 0) {
                item {
                    Surface(
                        color = ext.rentedContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = ext.rented,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${stats.activeRentalsCount} alquiler(es) en curso no se incluyen como dinero cobrado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Day / Week / Month totals
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompactRevenueCard("Hoy", stats.dayRevenueCop, Modifier.weight(1f))
                    CompactRevenueCard("Semana", stats.weekRevenueCop, Modifier.weight(1f))
                    CompactRevenueCard("Mes", stats.monthRevenueCop, Modifier.weight(1f))
                }
            }

            // Period chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val items = listOf(
                        ReportPeriod.TODAY to "Hoy",
                        ReportPeriod.WEEK to "Esta semana",
                        ReportPeriod.MONTH to "Este mes",
                        ReportPeriod.CUSTOM to if (stats.period == ReportPeriod.CUSTOM) {
                            "${RentalTimeFormatter.formatShortDate(stats.startDate)} - ${RentalTimeFormatter.formatShortDate(stats.endDate)}"
                        } else {
                            "Personalizado"
                        },
                    )
                    items(items) { (period, label) ->
                        FilterChip(
                            selected = stats.period == period,
                            onClick = {
                                if (period == ReportPeriod.CUSTOM) {
                                    showDatePicker = true
                                } else {
                                    allHistory = false
                                    viewModel.selectPeriod(period)
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }

            item {
                SurfaceCard {
                    SectionHeader(
                        title = "Reportes y exportaciones",
                        subtitle = "Descarga datos reales guardados en Room",
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { allHistory = false; showDatePicker = true }) { Text("Seleccionar día o rango") }
                        TextButton(onClick = { allHistory = true }) { Text("Historial completo") }
                    }
                    val selectedCount = if (allHistory) allRentals.size else
                        ReportFileGenerator.filterByStartDate(allRentals, stats.startDate, stats.endDate, zone).size
                    Text(
                        text = "$selectedCount alquiler(es) • ${if (allHistory) "Todo el historial" else "${stats.startDate} a ${stats.endDate}"}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { export("xlsx") }) { Text("Excel (.xlsx)") }
                        TextButton(onClick = { export("pdf") }) { Text("PDF") }
                        TextButton(onClick = { export("csv") }) { Text("CSV") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { share("xlsx") }) { Text("Compartir Excel") }
                        TextButton(onClick = { share("pdf") }) { Text("Compartir PDF") }
                        TextButton(onClick = { share("csv") }) { Text("Compartir CSV") }
                    }
                }
            }

            // Period KPIs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiMetricCard(
                        label = "Ingresos periodo",
                        value = CopFormatter.format(stats.periodRevenueCop),
                        subtitle = "Extra: ${CopFormatter.format(stats.periodAdditionalRevenueCop)}",
                        icon = Icons.Rounded.AttachMoney,
                        accentColor = ext.revenue,
                        accentContainer = ext.revenueContainer,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        label = "Alquileres",
                        value = stats.periodRentalsCount.toString(),
                        subtitle = "Ticket prom: ${CopFormatter.format(stats.averageTicketCop)}",
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        accentColor = ext.rented,
                        accentContainer = ext.rentedContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiMetricCard(
                        label = "Tiempo total",
                        value = RentalTimeFormatter.formatDurationMinutes(stats.totalRentedMinutes),
                        subtitle = "Extra: ${stats.totalExtraMinutes} min",
                        icon = Icons.Rounded.Schedule,
                        accentColor = ext.maintenance,
                        accentContainer = ext.maintenanceContainer,
                        modifier = Modifier.weight(1f),
                    )
                    KpiMetricCard(
                        label = "Duración promedio",
                        value = RentalTimeFormatter.formatDurationMinutes(stats.averageDurationMinutes),
                        subtitle = "${stats.totalContractedMinutes} min contrat.",
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        accentColor = ext.available,
                        accentContainer = ext.availableContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Revenue Bar Chart
            item {
                SurfaceCard {
                    Text(
                        text = "Ingresos por día",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${RentalTimeFormatter.formatDate(stats.startDate)} – ${RentalTimeFormatter.formatDate(stats.endDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    if (stats.dailySeries.all { it.revenueCop == 0L }) {
                        Text(
                            text = "Sin ingresos registrados en este periodo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    } else {
                        RevenueBarChart(series = stats.dailySeries)
                    }
                }
            }

            // Fleet Status Donut Chart
            item {
                val totalFleet = stats.fleetStatusCounts.values.sum()
                if (totalFleet > 0) {
                    SurfaceCard {
                        Text("Distribución actual de la flota", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(14.dp))
                        FleetDonutSection(stats.fleetStatusCounts)
                    }
                }
            }

            // Top Motorcycles Ranking
            item {
                SectionHeader(
                    title = "Motocicletas más utilizadas",
                    subtitle = "Ordenadas por cantidad de alquileres finalizados",
                )
            }

            if (stats.topMotorcycles.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.Assessment,
                        title = "Aún sin datos de uso",
                        description = "Cuando finalices alquileres en el periodo seleccionado verás el ranking aquí.",
                    )
                }
            } else {
                items(stats.topMotorcycles, key = { it.motorcycleId }) { moto ->
                    val progress by animateFloatAsState(moto.shareFraction.coerceIn(0f, 1f), tween(500), label = "share")
                    SurfaceCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                ColorDot(moto.colorHex, size = 12.dp)
                                Column {
                                    Text(
                                        text = "${moto.reference} • ${moto.colorName}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "${moto.rentalsCount} alquiler(es) • ${RentalTimeFormatter.formatDurationMinutes(moto.totalMinutes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = CopFormatter.format(moto.totalRevenueCop),
                                style = MotorRentalTheme.tabularStyle(
                                    MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                ),
                                color = ext.revenue,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = Color(moto.colorHex),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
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
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            allHistory = false
                            viewModel.setCustomRange(
                                start = Instant.ofEpochMilli(s).atZone(ZoneOffset.UTC).toLocalDate(),
                                end = Instant.ofEpochMilli(e).atZone(ZoneOffset.UTC).toLocalDate(),
                            )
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
            DateRangePicker(state = pickerState, modifier = Modifier.height(420.dp))
        }
    }
}

@Composable
private fun CompactRevenueCard(label: String, amountCop: Long, modifier: Modifier = Modifier) {
    val ext = MotorRentalTheme.extendedColors
    SurfaceCard(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = CopFormatter.format(amountCop),
            style = MotorRentalTheme.tabularStyle(
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            ),
            color = ext.revenue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RevenueBarChart(series: List<DailyRevenuePoint>) {
    val ext = MotorRentalTheme.extendedColors
    val visibleSeries = if (series.size > 14) series.takeLast(14) else series
    val maxRevenue = visibleSeries.maxOfOrNull { it.revenueCop }?.coerceAtLeast(1L) ?: 1L
    val barColor = ext.revenue
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant
    val peakColor = MaterialTheme.colorScheme.secondary

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
        ) {
            val count = visibleSeries.size.coerceAtLeast(1)
            val gap = 8.dp.toPx()
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(6.dp.toPx())
            visibleSeries.forEachIndexed { idx, point ->
                val ratio = point.revenueCop.toFloat() / maxRevenue.toFloat()
                val height = if (point.revenueCop == 0L) 6.dp.toPx() else (size.height * ratio).coerceAtLeast(8.dp.toPx())
                val x = idx * (barWidth + gap)
                val y = size.height - height
                drawRoundRect(
                    color = when {
                        point.revenueCop == 0L -> emptyBarColor
                        point.revenueCop == maxRevenue -> peakColor
                        else -> barColor
                    },
                    topLeft = Offset(x, y),
                    size = Size(barWidth, height),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = RentalTimeFormatter.formatShortDate(visibleSeries.first().date),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Máx: ${CopFormatter.format(maxRevenue)}",
                style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.labelSmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = RentalTimeFormatter.formatShortDate(visibleSeries.last().date),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FleetDonutSection(counts: Map<MotorcycleStatus, Int>) {
    val total = counts.values.sum().coerceAtLeast(1)
    val ordered = listOf(
        MotorcycleStatus.AVAILABLE,
        MotorcycleStatus.RENTED,
        MotorcycleStatus.MAINTENANCE,
        MotorcycleStatus.OUT_OF_SERVICE,
    )
    val slices = ordered.map { status -> status to (counts[status] ?: 0) }
    val visualsMap = ordered.associateWith { it.toVisuals() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Butt)
                var startAngle = -90f
                slices.forEach { (status, count) ->
                    if (count > 0) {
                        val sweep = (count.toFloat() / total.toFloat()) * 360f
                        drawArc(
                            color = visualsMap[status]!!.contentColor,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = stroke,
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = total.toString(),
                    style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.titleLarge),
                )
                Text(
                    text = "Motos",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            slices.forEach { (status, count) ->
                val v = visualsMap[status]!!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(v.contentColor),
                        )
                        Text(v.label, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = count.toString(),
                        style = MotorRentalTheme.tabularStyle(
                            MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        ),
                    )
                }
            }
        }
    }
}
