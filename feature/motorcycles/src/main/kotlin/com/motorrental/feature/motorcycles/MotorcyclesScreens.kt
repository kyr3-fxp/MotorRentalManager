package com.motorrental.feature.motorcycles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.motorrental.core.ui.MotorcycleColorPalette
import com.motorrental.core.ui.MotorcycleThumbnail
import com.motorrental.core.ui.toVisuals
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleStatus

@Composable
fun MotorcyclesRoute(
    onOpenDetail: (String) -> Unit,
    onStartRental: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MotorcyclesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBatchDialog by remember { mutableStateOf(false) }
    var editingMoto by remember { mutableStateOf<Motorcycle?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is MotorcycleMessage.Info -> snackbarHostState.showSnackbar(msg.text)
                is MotorcycleMessage.Error -> snackbarHostState.showSnackbar(msg.text)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    title = "Flota de motocicletas",
                    subtitle = "${state.motorcycles.count { it.isActive }} activas registradas",
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Registrar moto")
                    }
                    OutlinedButton(
                        onClick = { showBatchDialog = true },
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.LibraryAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Por lote")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::updateSearch,
                    placeholder = { Text("Buscar por referencia, color, marca o placa") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.statusFilter == null,
                            onClick = { viewModel.selectStatusFilter(null) },
                            label = { Text("Todas") },
                        )
                    }
                    items(MotorcycleStatus.entries) { status ->
                        val visuals = status.toVisuals()
                        FilterChip(
                            selected = state.statusFilter == status,
                            onClick = {
                                viewModel.selectStatusFilter(if (state.statusFilter == status) null else status)
                            },
                            label = { Text(visuals.label) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.showInactive,
                            onClick = viewModel::toggleShowInactive,
                            label = { Text("Inactivas") },
                        )
                    }
                }
            }

            if (state.filtered.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.TwoWheeler,
                        title = if (state.motorcycles.isEmpty()) {
                            "Tu flota está vacía"
                        } else {
                            "Sin coincidencias"
                        },
                        description = if (state.motorcycles.isEmpty()) {
                            "Registra una motocicleta individual o usa 'Por lote' para cargar toda tu flota rápidamente."
                        } else {
                            "Prueba limpiando la búsqueda o cambiando los filtros."
                        },
                        actionLabel = if (state.motorcycles.isEmpty()) "Registrar primera moto" else null,
                        onAction = if (state.motorcycles.isEmpty()) ({ showCreateDialog = true }) else null,
                    )
                }
            } else {
                items(state.filtered, key = { it.id }) { moto ->
                    val visuals = moto.status.toVisuals()
                    SurfaceCard(
                        onClick = { onOpenDetail(moto.id) },
                        modifier = Modifier.fillMaxWidth(),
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
                                size = 48.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = moto.reference,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                    if (!moto.isActive) {
                                        StatusPill(
                                            text = "Inactiva",
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            leadingDot = false,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    ColorDot(colorHex = moto.colorHex, size = 10.dp)
                                    Text(
                                        text = listOfNotNull(
                                            moto.colorName,
                                            moto.brand,
                                            moto.model,
                                            moto.plate,
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            StatusPill(
                                text = visuals.label,
                                contentColor = visuals.contentColor,
                                containerColor = visuals.containerColor,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (moto.isActive && moto.status == MotorcycleStatus.AVAILABLE) {
                                OutlinedButton(
                                    onClick = { onStartRental(moto.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Alquilar")
                                }
                            }
                            OutlinedButton(
                                onClick = { editingMoto = moto },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Editar")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        MotorcycleFormDialog(
            title = "Registrar motocicleta",
            initial = null,
            isSubmitting = state.isSubmitting,
            onDismiss = { showCreateDialog = false },
            onSave = { ref, colorName, colorHex, brand, model, plate, imageUri, status ->
                viewModel.createMotorcycle(
                    reference = ref,
                    colorName = colorName,
                    colorHex = colorHex,
                    brand = brand,
                    model = model,
                    plate = plate,
                    imageUri = imageUri,
                    status = status,
                    onSuccess = { showCreateDialog = false },
                )
            },
        )
    }

    editingMoto?.let { moto ->
        MotorcycleFormDialog(
            title = "Editar ${moto.reference}",
            initial = moto,
            isSubmitting = state.isSubmitting,
            onDismiss = { editingMoto = null },
            onSave = { ref, colorName, colorHex, brand, model, plate, imageUri, _ ->
                viewModel.updateMotorcycle(
                    id = moto.id,
                    reference = ref,
                    colorName = colorName,
                    colorHex = colorHex,
                    brand = brand,
                    model = model,
                    plate = plate,
                    imageUri = imageUri,
                    onSuccess = { editingMoto = null },
                )
            },
        )
    }

    if (showBatchDialog) {
        BatchCreateDialog(
            isSubmitting = state.isSubmitting,
            suggestedStart = state.motorcycles.size + 1,
            onDismiss = { showBatchDialog = false },
            onCreate = { prefix, count, startNumber, colorName, colorHex ->
                viewModel.createBatch(
                    prefix = prefix,
                    count = count,
                    startNumber = startNumber,
                    colorName = colorName,
                    colorHex = colorHex,
                    onSuccess = { showBatchDialog = false },
                )
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MotorcycleDetailRoute(
    onBack: () -> Unit,
    onStartRental: (String) -> Unit,
    onOpenActiveRental: (String) -> Unit,
    viewModel: MotorcycleDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showEdit by remember { mutableStateOf(false) }
    var showDeactivateConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is MotorcycleMessage.Info -> snackbarHostState.showSnackbar(msg.text)
                is MotorcycleMessage.Error -> snackbarHostState.showSnackbar(msg.text)
            }
        }
    }

    val moto = state.motorcycle
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(moto?.reference ?: "Detalle de moto") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (moto != null) {
                        IconButton(onClick = { showEdit = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Editar")
                        }
                        if (moto.isActive) {
                            IconButton(onClick = { showDeactivateConfirm = true }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Desactivar")
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (moto == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Motocicleta no encontrada.")
            }
            return@Scaffold
        }

        val ext = MotorRentalTheme.extendedColors
        val visuals = moto.status.toVisuals()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SurfaceCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        MotorcycleThumbnail(
                            imageUri = moto.imageUri,
                            colorHex = moto.colorHex,
                            contentDescription = moto.reference,
                            size = 64.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = moto.reference,
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ColorDot(moto.colorHex, size = 12.dp)
                                Text(
                                    text = moto.colorName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val meta = listOfNotNull(moto.brand, moto.model, moto.plate?.let { "Placa: $it" })
                            if (meta.isNotEmpty()) {
                                Text(
                                    text = meta.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        StatusPill(visuals.label, visuals.contentColor, visuals.containerColor)
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    val activeRental = state.activeRental
                    if (activeRental != null) {
                        Button(
                            onClick = { onOpenActiveRental(activeRental.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.rented),
                        ) {
                            Text("Ver alquiler activo / devolver")
                        }
                    } else if (moto.isActive && moto.status == MotorcycleStatus.AVAILABLE) {
                        Button(
                            onClick = { onStartRental(moto.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ext.available),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(6.dp))
                            Text("INICIAR ALQUILER")
                        }
                    }
                }
            }

            if (moto.isActive) {
                item {
                    SurfaceCard {
                        Text(
                            text = "Estado operativo",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                MotorcycleStatus.AVAILABLE,
                                MotorcycleStatus.MAINTENANCE,
                                MotorcycleStatus.OUT_OF_SERVICE,
                            ).forEach { target ->
                                val targetVisuals = target.toVisuals()
                                FilterChip(
                                    selected = moto.status == target,
                                    enabled = state.activeRental == null,
                                    onClick = { viewModel.changeStatus(target) },
                                    label = { Text(targetVisuals.label) },
                                )
                            }
                        }
                        if (state.activeRental != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Confirma la devolución del alquiler en curso antes de cambiar el estado.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.overdue,
                            )
                        }
                    }
                }
            }

            item {
                val totalEarned = state.history.sumOf { it.totalAmountCop }
                SectionHeader(
                    title = "Historial de esta moto",
                    subtitle = "${state.history.size} alquiler(es) • ${CopFormatter.formatWithCurrency(totalEarned)}",
                )
            }

            if (state.history.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.TwoWheeler,
                        title = "Sin alquileres finalizados",
                        description = "Cuando se confirmen devoluciones para esta moto aparecerán aquí.",
                    )
                }
            } else {
                items(state.history, key = { it.id }) { rental ->
                    SurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = RentalTimeFormatter.formatDate(
                                        (rental.returnedAt ?: rental.startedAt).toEpochMilli(),
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = "${RentalTimeFormatter.formatTime(rental.startedAt.toEpochMilli())} → ${
                                        rental.returnedAt?.let { RentalTimeFormatter.formatTime(it.toEpochMilli()) } ?: "--:--"
                                    } (${rental.contractedMinutes}m + ${rental.extraMinutes}m extra)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = CopFormatter.format(rental.totalAmountCop),
                                style = MotorRentalTheme.tabularStyle(
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                ),
                                color = ext.revenue,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEdit && moto != null) {
        MotorcycleFormDialog(
            title = "Editar ${moto.reference}",
            initial = moto,
            isSubmitting = state.isSubmitting,
            onDismiss = { showEdit = false },
            onSave = { ref, colorName, colorHex, brand, model, plate, imageUri, _ ->
                viewModel.update(ref, colorName, colorHex, brand, model, plate, imageUri) {
                    showEdit = false
                }
            },
        )
    }

    if (showDeactivateConfirm && moto != null) {
        AlertDialog(
            onDismissRequest = { showDeactivateConfirm = false },
            title = { Text("Desactivar motocicleta") },
            text = {
                Text("Se ocultará '${moto.reference}' de la flota activa, pero todo su historial de alquileres permanecerá intacto.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeactivateConfirm = false
                        viewModel.deactivate(onSuccess = onBack)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Desactivar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeactivateConfirm = false }) { Text("Cancelar") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotorcycleFormDialog(
    title: String,
    initial: Motorcycle?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        reference: String,
        colorName: String,
        colorHex: Long,
        brand: String?,
        model: String?,
        plate: String?,
        imageUri: String?,
        status: MotorcycleStatus,
    ) -> Unit,
) {
    var reference by remember { mutableStateOf(initial?.reference.orEmpty()) }
    var colorName by remember { mutableStateOf(initial?.colorName ?: "Negra") }
    var colorHex by remember { mutableLongStateOf(initial?.colorHex ?: MotorcycleColorPalette.options.first().hex) }
    var brand by remember { mutableStateOf(initial?.brand.orEmpty()) }
    var model by remember { mutableStateOf(initial?.model.orEmpty()) }
    var plate by remember { mutableStateOf(initial?.plate.orEmpty()) }
    var imageUri by remember { mutableStateOf(initial?.imageUri.orEmpty()) }
    var status by remember { mutableStateOf(initial?.status ?: MotorcycleStatus.AVAILABLE) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text("Nombre o número *") },
                    placeholder = { Text("Ej: Moto 7, Naranja 7") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Color *", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MotorcycleColorPalette.options.forEach { opt ->
                        val selected = colorHex == opt.hex && colorName.equals(opt.name, ignoreCase = true)
                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable {
                                    colorName = opt.name
                                    colorHex = opt.hex
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(Color(opt.hex)),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = colorName,
                    onValueChange = {
                        colorName = it
                        colorHex = MotorcycleColorPalette.colorForName(it)
                    },
                    label = { Text("Nombre del color") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Marca (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Modelo (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it.uppercase() },
                    label = { Text("Placa (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = imageUri,
                    onValueChange = { imageUri = it },
                    label = { Text("Imagen URL / URI (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (initial == null) {
                    Text("Estado inicial", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            MotorcycleStatus.AVAILABLE,
                            MotorcycleStatus.MAINTENANCE,
                            MotorcycleStatus.OUT_OF_SERVICE,
                        ).forEach { s ->
                            FilterChip(
                                selected = status == s,
                                onClick = { status = s },
                                label = { Text(s.toVisuals().label) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        reference,
                        colorName,
                        colorHex,
                        brand.ifBlank { null },
                        model.ifBlank { null },
                        plate.ifBlank { null },
                        imageUri.ifBlank { null },
                        status,
                    )
                },
                enabled = !isSubmitting && reference.isNotBlank() && colorName.isNotBlank(),
            ) {
                Text(if (isSubmitting) "Guardando..." else "Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancelar") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchCreateDialog(
    isSubmitting: Boolean,
    suggestedStart: Int,
    onDismiss: () -> Unit,
    onCreate: (prefix: String, count: Int, startNumber: Int, colorName: String, colorHex: Long) -> Unit,
) {
    var prefix by remember { mutableStateOf("Moto") }
    var countText by remember { mutableStateOf("6") }
    var startText by remember { mutableStateOf(suggestedStart.toString()) }
    var colorName by remember { mutableStateOf("Negra") }
    var colorHex by remember { mutableLongStateOf(MotorcycleColorPalette.options.first().hex) }

    val count = countText.toIntOrNull() ?: 0
    val startNum = startText.toIntOrNull() ?: 1

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Carga rápida por lote") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ideal para registrar rápidamente tu flota actual (ej. 6, 15 o 55 motos).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = prefix,
                    onValueChange = { prefix = it },
                    label = { Text("Prefijo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = countText,
                        onValueChange = { if (it.length <= 3) countText = it.filter(Char::isDigit) },
                        label = { Text("Cantidad") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { if (it.length <= 4) startText = it.filter(Char::isDigit) },
                        label = { Text("Iniciar en #") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Color base", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MotorcycleColorPalette.options.forEach { opt ->
                        val selected = colorHex == opt.hex
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(opt.hex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    colorName = opt.name
                                    colorHex = opt.hex
                                },
                        )
                    }
                }
                if (count in 1..100) {
                    Text(
                        text = "Vista previa: \"$prefix $startNum\" … \"$prefix ${startNum + count - 1}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(prefix, count, startNum, colorName, colorHex) },
                enabled = !isSubmitting && count in 1..100,
            ) {
                Text(if (isSubmitting) "Creando..." else "Crear $count")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancelar") }
        },
    )
}
