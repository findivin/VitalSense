package com.example.chs.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.ble.ConnectionState
import com.example.chs.ble.VitalsPacket
import com.example.chs.model.Metric
import com.example.chs.model.Profile
import com.example.chs.model.Reading
import com.example.chs.ui.components.IconBadge
import com.example.chs.ui.components.ForwardIcon
import com.example.chs.ui.components.LoadingBox
import com.example.chs.ui.components.ProfilePicker
import com.example.chs.ui.components.SectionLabel
import com.example.chs.ui.components.StatusPill
import com.example.chs.ui.components.SurfaceCard
import com.example.chs.ui.components.accent
import com.example.chs.ui.components.romanianDate
import com.example.chs.ui.components.romanian
import com.example.chs.ui.components.symbol
import com.example.chs.ui.theme.ActivityAccent
import com.example.chs.ui.theme.DeviceAccent
import com.example.chs.ui.theme.TempAccent
import com.example.chs.ui.water.WaterCard
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.ui.graphics.vector.ImageVector
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Ruta: leaga ecranul de ViewModel. */
@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onOpenDevice: () -> Unit,
    onOpenMetric: (Metric) -> Unit,
    onOpenTemperature: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenWater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onSelectProfile = viewModel::selectProfile,
        onAddProfile = viewModel::addProfile,
        onOpenDevice = onOpenDevice,
        onOpenMetric = onOpenMetric,
        onOpenTemperature = onOpenTemperature,
        onOpenActivity = onOpenActivity,
        onOpenWater = onOpenWater,
        modifier = modifier,
    )
}

/** Dashboard: salut, profil, dispozitiv si ultimele valori. Fara logica, doar afisare. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onSelectProfile: (Profile) -> Unit,
    onAddProfile: (String, Int?, String) -> Unit,
    onOpenDevice: () -> Unit,
    onOpenMetric: (Metric) -> Unit,
    onOpenTemperature: () -> Unit = {},
    onOpenActivity: () -> Unit = {},
    onOpenWater: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val selected = state.selected ?: return LoadingBox(modifier)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(
            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", romanian))
                .replaceFirstChar { it.titlecase(romanian) },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(greeting(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        ProfilePicker(state.profiles, selected, onSelectProfile, onAddProfile)

        SectionLabel("Dispozitiv")
        DeviceCard(state.device, state.vitals, onOpenDevice)
        Spacer(Modifier.height(12.dp))
        val vitals = state.vitals.takeIf { state.device is ConnectionState.Connected }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiniCard(
                icon = Icons.Rounded.Thermostat,
                accent = TempAccent,
                title = "Temperatură",
                value = vitals?.skinTemp?.let { String.format(romanian, "%.1f °C", it) } ?: "--",
                modifier = Modifier.weight(1f),
                onClick = onOpenTemperature,
            )
            MiniCard(
                icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                accent = ActivityAccent,
                title = "Activitate",
                value = vitals?.takeIf { it.motionSensorOk }?.activity?.label ?: "--",
                modifier = Modifier.weight(1f),
                onClick = onOpenActivity,
            )
        }

        SectionLabel("Măsurători")
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard(Metric.PULSE, state.latestPulse, Modifier.weight(1f)) { onOpenMetric(Metric.PULSE) }
            MetricCard(Metric.OXYGEN, state.latestOxygen, Modifier.weight(1f)) { onOpenMetric(Metric.OXYGEN) }
        }
        Spacer(Modifier.height(12.dp))
        state.water?.let { WaterCard(it, onOpenWater) }
        Spacer(Modifier.height(20.dp))
        Text(
            "Măsurătorile sunt orientative și nu reprezintă un diagnostic medical.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Bună dimineața"
    in 12..17 -> "Bună ziua"
    else -> "Bună seara"
}

@Composable
fun DeviceCard(state: ConnectionState, vitals: VitalsPacket?, onClick: () -> Unit) {
    val connected = state is ConnectionState.Connected

    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    SurfaceCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Bluetooth, DeviceAccent)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("VitalSense", style = MaterialTheme.typography.titleMedium)
                Text("Bluetooth • senzori purtabili", style = MaterialTheme.typography.bodySmall, color = muted)
            }
            ForwardIcon(muted)
        }
        Spacer(Modifier.height(14.dp))
        val label = when (state) {
            is ConnectionState.Connected -> "Conectat"
            is ConnectionState.Connecting -> "Se conectează..."
            is ConnectionState.Reconnecting -> "Reconectare..."
            ConnectionState.Scanning -> "Caută..."
            else -> "Neconectat"
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusPill(label, if (connected) ActivityAccent else muted)
            Spacer(Modifier.weight(1f))
            val v = vitals
            if (connected && v != null) {
                Text("♥ ${v.bpm?.roundToInt() ?: "--"}", style = MaterialTheme.typography.titleMedium, color = Metric.PULSE.accent)
                Spacer(Modifier.width(12.dp))
                Text("O₂ ${v.spo2?.roundToInt() ?: "--"}%", style = MaterialTheme.typography.titleMedium, color = Metric.OXYGEN.accent)
            } else {
                Text("Atinge pentru conectare", style = MaterialTheme.typography.bodySmall, color = muted)
            }
        }
    }
}

@Composable
fun MetricCard(metric: Metric, latest: Reading?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxHeight(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            IconBadge(metric.symbol, metric.accent)
            Spacer(Modifier.height(14.dp))
            Text(metric.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            if (latest == null) {
                Text("--", style = MaterialTheme.typography.headlineMedium, color = metric.accent)
                Text("Nicio măsurătoare", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${latest.value}", style = MaterialTheme.typography.headlineMedium, color = metric.accent)
                    Spacer(Modifier.width(4.dp))
                    Text(metric.unit, style = MaterialTheme.typography.bodyMedium, color = metric.accent, modifier = Modifier.padding(bottom = 4.dp))
                }
                Text(
                    latest.time.atZone(ZoneId.systemDefault()).toLocalDate().format(romanianDate) + " • " + latest.source.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MiniCard(icon: ImageVector, accent: Color, title: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxHeight(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, accent, size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleMedium, color = accent, maxLines = 1)
            }
        }
    }
}
