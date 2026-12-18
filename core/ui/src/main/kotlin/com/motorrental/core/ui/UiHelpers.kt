package com.motorrental.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.motorrental.core.designsystem.theme.MotorRentalTheme
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.RentalStatus
import com.motorrental.domain.model.RoundingPolicy
import com.motorrental.domain.model.ThemeMode

@Immutable
data class StatusVisuals(
    val label: String,
    val contentColor: Color,
    val containerColor: Color,
)

@Composable
fun MotorcycleStatus.toVisuals(isOverdue: Boolean = false): StatusVisuals {
    val ext = MotorRentalTheme.extendedColors
    return when {
        isOverdue -> StatusVisuals("Vencido", ext.overdue, ext.overdueContainer)
        this == MotorcycleStatus.AVAILABLE -> StatusVisuals("Disponible", ext.available, ext.availableContainer)
        this == MotorcycleStatus.RENTED -> StatusVisuals("Alquilada", ext.rented, ext.rentedContainer)
        this == MotorcycleStatus.MAINTENANCE -> StatusVisuals("Mantenimiento", ext.maintenance, ext.maintenanceContainer)
        else -> StatusVisuals("Fuera de servicio", ext.outOfService, ext.outOfServiceContainer)
    }
}

@Composable
fun RentalStatus.toVisuals(): StatusVisuals {
    val ext = MotorRentalTheme.extendedColors
    return when (this) {
        RentalStatus.ACTIVE -> StatusVisuals("En curso", ext.rented, ext.rentedContainer)
        RentalStatus.OVERDUE -> StatusVisuals("Vencido", ext.overdue, ext.overdueContainer)
        RentalStatus.COMPLETED -> StatusVisuals("Finalizado", ext.available, ext.availableContainer)
    }
}

fun RoundingPolicy.displayName(): String = when (this) {
    RoundingPolicy.CEIL_MINUTE -> "Redondear hacia arriba"
    RoundingPolicy.FLOOR_MINUTE -> "Solo minutos completos"
    RoundingPolicy.HALF_UP_MINUTE -> "Redondeo 30 segundos"
    RoundingPolicy.GRACE_PERIOD_THEN_CEIL -> "Gracia configurable + techo"
}

fun RoundingPolicy.description(): String = when (this) {
    RoundingPolicy.CEIL_MINUTE -> "Cualquier segundo adicional cuenta como 1 minuto ($500 COP)."
    RoundingPolicy.FLOOR_MINUTE -> "Solo se cobran minutos adicionales completamente cumplidos."
    RoundingPolicy.HALF_UP_MINUTE -> "Desde 30 segundos extra se redondea al siguiente minuto."
    RoundingPolicy.GRACE_PERIOD_THEN_CEIL -> "Descuenta los minutos de gracia y luego redondea hacia arriba."
}

fun ThemeMode.displayName(): String = when (this) {
    ThemeMode.SYSTEM -> "Sistema"
    ThemeMode.LIGHT -> "Claro"
    ThemeMode.DARK -> "Oscuro"
}

data class MotoColorOption(val name: String, val hex: Long)

object MotorcycleColorPalette {
    val options: List<MotoColorOption> = listOf(
        MotoColorOption("Negra", 0xFF1F2937),
        MotoColorOption("Naranja", 0xFFEA580C),
        MotoColorOption("Gris", 0xFF64748B),
        MotoColorOption("Verde", 0xFF16A34A),
        MotoColorOption("Roja", 0xFFDC2626),
        MotoColorOption("Azul", 0xFF2563EB),
        MotoColorOption("Amarilla", 0xFFEAB308),
        MotoColorOption("Blanca", 0xFFE2E8F0),
        MotoColorOption("Morada", 0xFF7C3AED),
        MotoColorOption("Turquesa", 0xFF0D9488),
    )

    fun colorForName(name: String): Long =
        options.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.hex ?: 0xFF475569
}

@Composable
fun MotorcycleThumbnail(
    imageUri: String?,
    colorHex: Long,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val shape = RoundedCornerShape(14.dp)
    if (!imageUri.isNullOrBlank()) {
        AsyncImage(
            model = imageUri,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(colorHex).copy(alpha = 0.16f)),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(colorHex).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.TwoWheeler,
                contentDescription = contentDescription,
                tint = Color(colorHex),
                modifier = Modifier.size(size * 0.56f),
            )
        }
    }
}
