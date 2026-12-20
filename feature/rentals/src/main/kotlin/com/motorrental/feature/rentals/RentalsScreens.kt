package com.motorrental.feature.rentals

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motorrental.core.common.CopFormatter
import com.motorrental.core.common.RentalTimeFormatter
import com.motorrental.core.designsystem.component.ColorDot
import com.motorrental.core.designsystem.component.EmptyStateView
import com.motorrental.core.designsystem.component.StatusPill
import com.motorrental.core.designsystem.component.SurfaceCard
import com.motorrental.core.designsystem.theme.MotorRentalTheme
import com.motorrental.core.ui.MotorcycleThumbnail
import com.motorrental.core.ui.ReturnConfirmationDialog
import com.motorrental.core.ui.displayName
import com.motorrental.core.ui.toVisuals
import com.motorrental.domain.model.RentalStatus
import com.motorrental.domain.pricing.RentalPricingCalculator

private val DURATION_PRESETS = listOf(20, 25, 30, 40, 45, 60, 90, 120)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StartRentalRoute(
    onBack: () -> Unit,
    onRentalStarted: (rentalId: String) -> Unit,
    onRentalGroupStarted: (groupId: String) -> Unit,
    onGoToFleet: () -> Unit,
    viewModel: StartRentalViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = MotorRentalTheme.extendedColors

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is RentalNavEvent.RentalStarted -> onRentalStarted(event.rentalId)
                is RentalNavEvent.RentalGroupStarted -> onRentalGroupStarted(event.groupId)
                is RentalNavEvent.Error -> snackbarHostState.showSnackbar(event.message)
                RentalNavEvent.RentalReturned -> Unit
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Iniciar alquiler") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.availableMotorcycles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateView(
                    icon = Icons.Rounded.TwoWheeler,
                    title = "No hay motos disponibles",
                    description = "Todas tus motocicletas están ocupadas, en taller, o aún no has registrado motos.",
                    actionLabel = "Ir a Flota",
                    onAction = onGoToFleet,
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                OutlinedButton(
                    onClick = viewModel::toggleGroupMode,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.isGroupMode) "VOLVER A ALQUILER INDIVIDUAL" else "INICIAR ALQUILER GRUPAL") }
            }

            item {
                Text(
                    text = if (state.isGroupMode) {
                        "1. Selecciona las motocicletas del grupo"
                    } else "1. Selecciona una motocicleta disponible",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            items(state.availableMotorcycles, key = { it.id }) { moto ->
                val selected = if (state.isGroupMode) moto.id in state.selectedMotorcycleIds else moto.id == state.selectedMotorcycleId
                SurfaceCard(
                    onClick = { viewModel.selectMotorcycle(moto.id) },
                    borderColor = if (selected) ext.available else ext.cardBorder,
                    containerColor = if (selected) ext.availableContainer.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface,
                    contentPadding = PaddingValues(12.dp),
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
                            size = 42.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = moto.reference,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ColorDot(moto.colorHex, size = 10.dp)
                                Text(
                                    text = listOfNotNull(moto.colorName, moto.plate).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Seleccionada",
                                tint = ext.available,
                            )
                        }
                    }
                }
            }

            item {
                SurfaceCard {
                    Text(
                        text = "2. Duración contratada",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Mínimo 20 minutos (\$10.000 COP). Cada minuto adicional cuesta \$500 COP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DURATION_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = state.durationMinutes == preset,
                                onClick = { viewModel.selectPresetDuration(preset) },
                                label = { Text("$preset min") },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedIconButton(
                            onClick = { viewModel.incrementDuration(-5) },
                            enabled = state.durationMinutes > RentalPricingCalculator.MIN_DURATION_MINUTES,
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Restar 5 minutos")
                        }
                        OutlinedTextField(
                            value = state.durationText,
                            onValueChange = viewModel::updateDurationText,
                            label = { Text("Minutos") },
                            singleLine = true,
                            isError = state.validationError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedIconButton(onClick = { viewModel.incrementDuration(5) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Sumar 5 minutos")
                        }
                    }
                    val validationError = state.validationError
                    if (validationError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = validationError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            item {
                val validPrice = state.initialPriceCop
                val plannedEnd = if (validPrice != null) {
                    state.now.plusSeconds(state.durationMinutes.toLong() * 60L)
                } else {
                    null
                }
                SurfaceCard(
                    containerColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary,
                ) {
                    Text(
                        text = "3. Resumen del alquiler",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (state.isGroupMode) {
                                "${state.selectedMotorcycleIds.size} motocicleta(s)"
                            } else state.selectedMotorcycle?.reference ?: "-",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Text(
                            text = if (validPrice != null) "${state.durationMinutes} min" else "--",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Inicio: ${RentalTimeFormatter.formatTime(state.now.toEpochMilli())}",
                            style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.bodySmall),
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                        )
                        Text(
                            text = "Fin previsto: ${plannedEnd?.let { RentalTimeFormatter.formatTime(it.toEpochMilli()) } ?: "--:--"}",
                            style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.bodySmall),
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Total contratado",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Text(
                        text = validPrice?.let { price ->
                            CopFormatter.formatWithCurrency(if (state.isGroupMode) price * state.selectedMotorcycleIds.size else price)
                        } ?: "--",
                            style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.headlineSmall),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    if (validPrice != null) {
                        val extraContracted = (state.durationMinutes - RentalPricingCalculator.MIN_DURATION_MINUTES).coerceAtLeast(0)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Base \$10.000 + ($extraContracted min × \$500)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = viewModel::confirmStartRental,
                    enabled = !state.isSubmitting &&
                        (if (state.isGroupMode) state.selectedMotorcycleIds.isNotEmpty() else state.selectedMotorcycleId != null) &&
                        state.validationError == null &&
                        state.initialPriceCop != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.available,
                        contentColor = MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.isSubmitting) "INICIANDO..." else if (state.isGroupMode) "CONFIRMAR ALQUILER GRUPAL" else "CONFIRMAR E INICIAR ALQUILER",
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveRentalRoute(
    onBack: () -> Unit,
    onReturned: () -> Unit,
    onOpenGroup: (groupId: String) -> Unit,
    viewModel: ActiveRentalViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                RentalNavEvent.RentalReturned -> onReturned()
                is RentalNavEvent.Error -> snackbarHostState.showSnackbar(event.message)
                is RentalNavEvent.RentalStarted -> Unit
                is RentalNavEvent.RentalGroupStarted -> Unit
            }
        }
    }

    val rental = state.rental
    val ext = MotorRentalTheme.extendedColors

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(rental?.motorcycleReferenceSnapshot ?: "Alquiler activo") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (rental == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No se encontró el alquiler.")
            }
            return@Scaffold
        }

        val effectiveStatus = rental.effectiveStatus(state.now)
        val isOverdue = effectiveStatus == RentalStatus.OVERDUE
        val statusVisuals = effectiveStatus.toVisuals()
        val remainingMillis = rental.remainingMillis(state.now)
        val totalContractedMillis = (rental.contractedMinutes * 60_000L).coerceAtLeast(1L)
        val targetProgress = if (isOverdue) {
            1f
        } else {
            (1f - remainingMillis.toFloat() / totalContractedMillis.toFloat()).coerceIn(0f, 1f)
        }
        val animatedProgress by animateFloatAsState(targetProgress, tween(600), label = "timerArc")
        val arcColor by animateColorAsState(
            targetValue = if (isOverdue) ext.overdue else ext.rented,
            animationSpec = tween(300),
            label = "arcColor",
        )
        val breakdown = state.liveBreakdown

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            rental.groupId?.let { groupId ->
                item {
                    OutlinedButton(onClick = { onOpenGroup(groupId) }, modifier = Modifier.fillMaxWidth()) {
                        Text("VER PANEL DEL ALQUILER GRUPAL")
                    }
                }
            }
            if (isOverdue) {
                item {
                    SurfaceCard(
                        containerColor = ext.overdueContainer,
                        borderColor = ext.overdue,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ext.overdue)
                            Column {
                                Text(
                                    text = "TIEMPO VENCIDO",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ext.overdue,
                                )
                                Text(
                                    text = "La motocicleta permanece ocupada hasta que pulses CONFIRMAR DEVOLUCIÓN.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            item {
                SurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isOverdue) ext.overdue.copy(alpha = 0.6f) else ext.cardBorder,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ColorDot(rental.motorcycleColorHexSnapshot, size = 14.dp)
                            Text(
                                text = "${rental.motorcycleReferenceSnapshot} • ${rental.motorcycleColorNameSnapshot}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        StatusPill(statusVisuals.label, statusVisuals.contentColor, statusVisuals.containerColor)
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Animated circular progress timer
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(modifier = Modifier.size(210.dp)) {
                            val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = stroke,
                            )
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isOverdue) "EXCEDIDO" else "RESTANTE",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isOverdue) ext.overdue else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = RentalTimeFormatter.formatCountdown(remainingMillis),
                                style = MotorRentalTheme.tabularStyle(
                                    MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                ),
                                color = if (isOverdue) ext.overdue else MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Fin previsto: ${RentalTimeFormatter.formatTime(rental.plannedEndAt.toEpochMilli())}",
                                style = MotorRentalTheme.tabularStyle(MaterialTheme.typography.bodySmall),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                SurfaceCard {
                    Text("Detalle de tiempos", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    DetailRow("Hora de inicio", RentalTimeFormatter.formatTimeWithSeconds(rental.startedAt.toEpochMilli()))
                    DetailRow("Duración contratada", "${rental.contractedMinutes} min")
                    DetailRow("Fin previsto", RentalTimeFormatter.formatTime(rental.plannedEndAt.toEpochMilli()))
                    if (rental.returnedAt != null) {
                        DetailRow("Devolución real", RentalTimeFormatter.formatTimeWithSeconds(rental.returnedAt!!.toEpochMilli()))
                    }
                }
            }

            item {
                SurfaceCard {
                    Text(
                        text = if (rental.isFinished) "Liquidación final" else "Cobro estimado en tiempo real",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    DetailRow("Precio inicial", CopFormatter.formatWithCurrency(rental.initialAmountCop))
                    DetailRow(
                        "Minutos adicionales",
                        "${breakdown?.extraMinutes ?: rental.extraMinutes} min",
                        highlight = (breakdown?.extraMinutes ?: rental.extraMinutes) > 0,
                    )
                    DetailRow(
                        "Importe adicional",
                        CopFormatter.formatWithCurrency(breakdown?.additionalAmountCop ?: rental.additionalAmountCop),
                        highlight = (breakdown?.additionalAmountCop ?: rental.additionalAmountCop) > 0L,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = ext.cardBorder)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (rental.isFinished) "Total cobrado" else "Total estimado actual",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = CopFormatter.formatWithCurrency(breakdown?.totalAmountCop ?: rental.totalAmountCop),
                            style = MotorRentalTheme.tabularStyle(
                                MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            ),
                            color = if (isOverdue && !rental.isFinished) ext.overdue else ext.revenue,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Redondeo: ${state.settings.roundingPolicy.displayName()}" +
                            if (state.settings.gracePeriodMinutes > 0) " (${state.settings.gracePeriodMinutes} min gracia)" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!rental.isFinished) {
                item {
                    Button(
                        onClick = viewModel::requestReturnPreview,
                        enabled = !state.isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isOverdue) ext.overdue else ext.available,
                            contentColor = MaterialTheme.colorScheme.surface,
                        ),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CONFIRMAR DEVOLUCIÓN", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    state.pendingReturnSummary?.let { summary ->
        ReturnConfirmationDialog(
            summary = summary,
            isSubmitting = state.isSubmitting,
            onConfirm = viewModel::confirmReturn,
            onDismiss = viewModel::dismissReturnPreview,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RentalGroupRoute(
    groupId: String,
    onBack: () -> Unit,
    viewModel: RentalGroupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Grupo ${groupId.take(8)}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val activeCount = state.rentals.count { !it.isFinished }
            item {
                SurfaceCard {
                    Text(
                        text = when {
                            state.rentals.isEmpty() -> "Grupo no encontrado"
                            activeCount == 0 -> "COMPLETADO"
                            activeCount < state.rentals.size -> "PARCIALMENTE DEVUELTO"
                            else -> "ACTIVO"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text("${state.rentals.size} motocicleta(s) • Total registrado: ${CopFormatter.formatWithCurrency(state.rentals.sumOf { it.totalAmountCop })}")
                    state.rentals.firstOrNull()?.let { first ->
                        Text("Inicio ${RentalTimeFormatter.formatTime(first.startedAt.toEpochMilli())} • ${first.contractedMinutes} min contratados")
                        Text("Fin previsto ${RentalTimeFormatter.formatTime(first.plannedEndAt.toEpochMilli())}")
                    }
                }
            }
            items(state.rentals, key = { it.id }) { rental ->
                val active = !rental.isFinished
                val overdue = active && !state.now.isBefore(rental.plannedEndAt)
                SurfaceCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rental.motorcycleReferenceSnapshot, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(if (active) {
                                if (overdue) "VENCIDA • ${((state.now.toEpochMilli() - rental.plannedEndAt.toEpochMilli()).coerceAtLeast(0L) / 60_000L)} min excedidos"
                                else "ALQUILADA • ${((rental.plannedEndAt.toEpochMilli() - state.now.toEpochMilli()).coerceAtLeast(0L) / 60_000L)} min restantes"
                            } else "DEVUELTA • ${RentalTimeFormatter.formatTime(rental.returnedAt!!.toEpochMilli())}")
                            Text("Base ${CopFormatter.formatWithCurrency(rental.initialAmountCop)} • Adicional ${CopFormatter.formatWithCurrency(rental.additionalAmountCop)} • Total ${CopFormatter.formatWithCurrency(rental.totalAmountCop)}")
                        }
                        if (active) {
                            Button(onClick = { viewModel.requestReturn(rental.id) }) { Text("CONFIRMAR DEVOLUCIÓN") }
                        }
                    }
                }
            }
        }
        state.pendingReturnSummary?.let { summary ->
            ReturnConfirmationDialog(
                summary = summary,
                isSubmitting = state.isSubmitting,
                onConfirm = viewModel::confirmReturn,
                onDismiss = viewModel::dismissReturn,
            )
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    val ext = MotorRentalTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MotorRentalTheme.tabularStyle(
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            ),
            color = if (highlight) ext.overdue else MaterialTheme.colorScheme.onSurface,
        )
    }
}
