package com.motorrental.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.motorrental.core.common.RentalTimeFormatter
import com.motorrental.core.designsystem.component.SectionHeader
import com.motorrental.core.designsystem.component.SurfaceCard
import com.motorrental.core.designsystem.theme.MotorRentalTheme
import com.motorrental.core.ui.description
import com.motorrental.core.ui.displayName
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.model.ThemeMode

@Composable
fun SettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = state.settings
    val ext = MotorRentalTheme.extendedColors
    var showLogsDialog by remember { mutableStateOf(false) }
    var businessNameDraft by remember(settings.businessName) { mutableStateOf(settings.businessName) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.setNotificationsEnabled(granted)
    }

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
                    title = "Configuración",
                    subtitle = "Preferencias persistidas localmente (offline-first)",
                )
            }

            // Business name
            item {
                SurfaceCard {
                    Text("Nombre del negocio", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = businessNameDraft,
                            onValueChange = { businessNameDraft = it },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { viewModel.setBusinessName(businessNameDraft) },
                            enabled = businessNameDraft.isNotBlank() && businessNameDraft != settings.businessName,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Guardar")
                        }
                    }
                }
            }

            // Tariff reference (read-only rule)
            item {
                SurfaceCard(
                    containerColor = MaterialTheme.colorScheme.primary,
                    borderColor = MaterialTheme.colorScheme.primary,
                ) {
                    Text(
                        text = "Tarifa vigente (regla fija)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Duración mínima: 20 minutos\n• Precio mínimo: \$10.000 COP\n• Minuto adicional: \$500 COP\n• Fórmula: Total = 10.000 + (minutos adicionales × 500)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                    )
                }
            }

            // Theme
            item {
                SurfaceCard {
                    Text("Apariencia", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.displayName()) },
                            )
                        }
                    }
                }
            }

            // Rounding policy
            item {
                SurfaceCard {
                    Text("Política de redondeo (tiempo adicional)", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Aplica únicamente al exceder la hora prevista de devolución.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    RoundingPolicy.entries.forEachIndexed { idx, policy ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setRoundingPolicy(policy) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            RadioButton(
                                selected = settings.roundingPolicy == policy,
                                onClick = { viewModel.setRoundingPolicy(policy) },
                            )
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Text(
                                    text = policy.displayName(),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                )
                                Text(
                                    text = policy.description(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (idx < RoundingPolicy.entries.lastIndex) {
                            HorizontalDivider(color = ext.cardBorder)
                        }
                    }
                    if (settings.roundingPolicy == RoundingPolicy.GRACE_PERIOD_THEN_CEIL) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Minutos de gracia: ${settings.gracePeriodMinutes} min",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Slider(
                            value = settings.gracePeriodMinutes.toFloat(),
                            onValueChange = { viewModel.setGracePeriod(it.toInt()) },
                            valueRange = 0f..5f,
                            steps = 4,
                        )
                    }
                }
            }

            // Notifications
            item {
                SurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Alertas de vencimiento", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Notificar mediante WorkManager cuando un alquiler llegue a cero.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.notificationsEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setNotificationsEnabled(enable)
                                }
                            },
                        )
                    }
                }
            }

            // Diagnostics
            item {
                SurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Registro de diagnóstico", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${state.logs.size} evento(s) reciente(s) guardados localmente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showLogsDialog = true }) {
                            Text("Ver logs")
                        }
                    }
                }
            }
        }
    }

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { Text("Eventos del sistema") },
            text = {
                if (state.logs.isEmpty()) {
                    Text("No hay registros aún.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.logs, key = { it.id }) { entry ->
                            Column {
                                Text(
                                    text = "[${entry.level}] ${entry.tag} • ${RentalTimeFormatter.formatTimeWithSeconds(entry.timestamp.toEpochMilli())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (entry.level == "ERROR") ext.overdue else MaterialTheme.colorScheme.primary,
                                )
                                Text(entry.message, style = MaterialTheme.typography.bodySmall)
                                if (!entry.detail.isNullOrBlank()) {
                                    Text(
                                        entry.detail!!,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider(color = ext.cardBorder, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogsDialog = false }) { Text("Cerrar") }
            },
            dismissButton = {
                if (state.logs.isNotEmpty()) {
                    TextButton(onClick = viewModel::clearLogs) { Text("Limpiar") }
                }
            },
        )
    }
}
