package com.motorrental.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.motorrental.core.common.CopFormatter
import com.motorrental.core.common.RentalTimeFormatter
import com.motorrental.core.designsystem.theme.MotorRentalTheme
import com.motorrental.domain.model.ReturnSummary
import com.motorrental.domain.model.PricingBreakdown

@Composable
fun ReturnConfirmationDialog(
    summary: ReturnSummary,
    isSubmitting: Boolean,
    onConfirm: (PricingBreakdown) -> Unit,
    onDismiss: () -> Unit,
) {
    val hasExtra = summary.pricing.extraMinutes > 0
    val ext = MotorRentalTheme.extendedColors
    var collectExtra by remember(summary) { mutableStateOf(true) }
    var minutes by remember(summary) { mutableStateOf(summary.pricing.extraMinutes.toString()) }
    var amount by remember(summary) { mutableStateOf(summary.pricing.additionalAmountCop.toString()) }
    val charge = if (collectExtra) amount.toLongOrNull()?.coerceAtLeast(0L) ?: 0L else 0L
    val editablePricing = summary.pricing.copy(
        extraMinutes = if (collectExtra) minutes.toIntOrNull()?.coerceAtLeast(0) ?: 0 else 0,
        additionalAmountCop = charge,
        totalAmountCop = summary.pricing.initialAmountCop + charge,
    )

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        icon = {
            Icon(
                imageVector = if (hasExtra) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (hasExtra) ext.overdue else ext.available,
            )
        },
        title = {
            Text(
                text = "Confirmar devolución",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${summary.rental.motorcycleReferenceSnapshot} • ${summary.rental.motorcycleColorNameSnapshot}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SummaryRow("Hora inicio", RentalTimeFormatter.formatTime(summary.rental.startedAt.toEpochMilli()))
                        SummaryRow("Fin previsto", RentalTimeFormatter.formatTime(summary.rental.plannedEndAt.toEpochMilli()))
                        SummaryRow("Devolución real", RentalTimeFormatter.formatTime(summary.returnedAt.toEpochMilli()))
                        SummaryRow("Contratado", "${summary.pricing.contractedMinutes} min")
                        SummaryRow(
                            "Tiempo adicional",
                            "${summary.pricing.extraMinutes} min",
                            highlight = hasExtra,
                        )
                    }
                }

                HorizontalDivider(color = ext.cardBorder)

                SummaryRow("Precio inicial", CopFormatter.formatWithCurrency(summary.pricing.initialAmountCop))
                Text("¿Deseas cobrar el tiempo adicional?", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { collectExtra = true }) { Text(if (collectExtra) "✓ Sí, agregar excedente" else "Sí, agregar excedente") }
                    TextButton(onClick = { collectExtra = false }) { Text(if (!collectExtra) "✓ No, omitir excedente" else "No, omitir excedente") }
                }
                if (collectExtra) {
                    OutlinedTextField(value = minutes, onValueChange = { raw ->
                        val next = raw.filter(Char::isDigit).take(5)
                        minutes = next
                        amount = ((next.toLongOrNull() ?: 0L) * 500L).toString()
                    }, label = { Text("Minutos adicionales") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit).take(12) }, label = { Text("Valor excedente (COP)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
                SummaryRow(
                    "Cobro adicional",
                    CopFormatter.formatWithCurrency(charge),
                    highlight = hasExtra,
                )
                SummaryRow(
                    label = "TOTAL A COBRAR",
                    value = CopFormatter.formatWithCurrency(editablePricing.totalAmountCop),
                    bold = true,
                )

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Política aplicada: ${summary.pricing.roundingPolicy.displayName()}" +
                        if (summary.pricing.gracePeriodMinutes > 0) " (${summary.pricing.gracePeriodMinutes} min gracia)" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(editablePricing) },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.available,
                    contentColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                Text(if (isSubmitting) "Finalizando..." else "CONFIRMAR Y LIBERAR")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancelar")
            }
        },
    )
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    bold: Boolean = false,
    highlight: Boolean = false,
) {
    val ext = MotorRentalTheme.extendedColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (bold) {
                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MotorRentalTheme.tabularStyle(
                if (bold) {
                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                } else {
                    MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                },
            ),
            color = when {
                highlight -> ext.overdue
                bold -> ext.revenue
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}
