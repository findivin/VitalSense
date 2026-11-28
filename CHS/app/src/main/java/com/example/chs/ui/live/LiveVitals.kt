package com.example.chs.ui.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.chs.ble.VitalsPacket
import com.example.chs.ui.components.IconBadge
import com.example.chs.ui.theme.ActivityAccent
import com.example.chs.ui.theme.OxygenAccent
import com.example.chs.ui.theme.PulseAccent
import com.example.chs.ui.theme.TempAccent
import java.util.Locale

/** Dalele cu valorile live de la dispozitiv; fiecare deschide ecranul de detaliu. */
@Composable
fun LiveVitals(
    v: VitalsPacket,
    stale: Boolean,
    onOpenPulse: () -> Unit = {},
    onOpenOxygen: () -> Unit = {},
    onOpenTemperature: () -> Unit = {},
    onOpenActivity: () -> Unit = {},
) {
    val alpha = if (stale) 0.4f else 1f

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricTile(
            title = "Puls",
            icon = Icons.Rounded.Favorite,
            onClick = onOpenPulse,
            value = v.bpm?.let { "%.0f".format(it) } ?: "--",
            unit = "bpm",
            hint = pulseHint(v),
            accent = PulseAccent,
            alpha = alpha,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            title = "SpO₂",
            symbol = "O₂",
            onClick = onOpenOxygen,
            value = v.spo2?.let { "%.0f".format(it) } ?: "--",
            unit = "%",
            hint = when {
                !v.pulseSensorOk -> "Senzor indisponibil"
                v.spo2 == null && v.bpm != null -> "Se măsoară..."
                v.spo2 == null -> ""
                else -> "Estimare"
            },
            accent = OxygenAccent,
            alpha = alpha,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricTile(
            title = "Temp. piele",
            icon = Icons.Rounded.Thermostat,
            onClick = onOpenTemperature,
            value = v.skinTemp?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
            unit = "°C",
            hint = when {
                !v.tempSensorOk -> "Senzor indisponibil"
                v.skinTemp == null -> ""
                v.tempStable -> "Stabilă"
                else -> "Se stabilizează..."
            },
            accent = TempAccent,
            alpha = alpha,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            title = "Activitate",
            icon = Icons.AutoMirrored.Rounded.DirectionsRun,
            onClick = onOpenActivity,
            value = if (v.motionSensorOk) v.activity.label else "--",
            unit = "",
            hint = if (v.motionSensorOk) String.format(Locale.US, "%.3f g", v.activityRms) else "Senzor indisponibil",
            accent = ActivityAccent,
            alpha = alpha,
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(12.dp))
    Text(
        "Calitate semnal (PI): ${String.format(Locale.US, "%.2f", v.perfusionIndex)} % • " +
            "dispozitiv pornit de ${v.uptimeSeconds / 60} min",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

fun pulseHint(v: VitalsPacket): String = when {
    !v.pulseSensorOk -> "Senzor indisponibil"
    !v.fingerPresent -> "Așază degetul pe senzor"
    v.saturated -> "Apasă mai ușor"
    v.signalUnstable -> "Ține degetul nemișcat"
    v.bpm == null -> "Se măsoară..."
    else -> ""
}

@Composable
fun MetricTile(
    title: String,
    value: String,
    unit: String,
    hint: String,
    accent: Color,
    alpha: Float,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    symbol: String? = null,
    onClick: () -> Unit = {},
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) IconBadge(icon, accent.copy(alpha = alpha), size = 36.dp)
                else IconBadge(symbol.orEmpty(), accent.copy(alpha = alpha), size = 36.dp, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, style = MaterialTheme.typography.headlineLarge, color = accent.copy(alpha = alpha), maxLines = 1)
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    Text(unit, style = MaterialTheme.typography.bodyMedium, color = accent.copy(alpha = alpha), modifier = Modifier.padding(bottom = 6.dp))
                }
            }
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, minLines = 1)
        }
    }
}

