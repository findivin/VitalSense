package com.example.chs.ui.history

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.ble.ConnectionState
import com.example.chs.domain.Period
import com.example.chs.model.Metric
import com.example.chs.model.Profile
import com.example.chs.model.Reading
import com.example.chs.model.Source
import com.example.chs.ui.LocalAppContainer
import com.example.chs.ui.components.GradientCard
import com.example.chs.ui.components.IconBadge
import com.example.chs.ui.components.LoadingBox
import com.example.chs.ui.components.ProfilePicker
import com.example.chs.ui.components.PulseChart
import com.example.chs.ui.components.ScreenHeader
import com.example.chs.ui.components.SectionLabel
import com.example.chs.ui.components.StatusPill
import com.example.chs.ui.components.accent
import com.example.chs.ui.components.gradient
import com.example.chs.ui.components.romanian
import com.example.chs.ui.components.romanianDate
import com.example.chs.ui.components.symbol
import com.example.chs.ui.theme.DeviceAccent
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Ruta: leaga ecranul de ViewModel si cere permisiunea BODY_SENSORS
 * inainte de o masurare cu telefonul (permisiunile tin de UI, nu de ViewModel).
 */
@Composable
fun HistoryRoute(
    viewModel: HistoryViewModel,
    onBack: () -> Unit,
    onMeasure: (Metric, Source) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
        if (granted) onMeasure(viewModel.metric, Source.PHONE)
    }
    HistoryScreen(
        state = state,
        permissionDenied = permissionDenied,
        onBack = onBack,
        onMeasure = { source ->
            permissionDenied = false
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.BODY_SENSORS) == PackageManager.PERMISSION_GRANTED
            when {
                source == Source.DEVICE || granted -> onMeasure(viewModel.metric, source)
                else -> permission.launch(Manifest.permission.BODY_SENSORS)
            }
        },
        onPeriod = viewModel::setPeriod,
        onPrevious = viewModel::previous,
        onNext = viewModel::next,
        onSelectProfile = viewModel::selectProfile,
        onAddProfile = viewModel::addProfile,
        modifier = modifier,
    )
}

/** Istoric si statistici pentru un parametru: medie, grafic pe zile/saptamani/luni, ultimele valori. */
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    permissionDenied: Boolean,
    onBack: () -> Unit,
    onMeasure: (Source) -> Unit,
    onPeriod: (Period) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSelectProfile: (Profile) -> Unit,
    onAddProfile: (String, Int?, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val metric = state.metric
    val selected = state.selected ?: return LoadingBox(modifier)
    val start = state.start ?: return LoadingBox(modifier)
    val end = state.end ?: return LoadingBox(modifier)
    val period = state.period
    val readings = state.readings
    val average = state.average?.toString() ?: "--"
    var choosingSource by remember { mutableStateOf(false) }
    if (choosingSource) {
        SourceDialog(metric, onDismiss = { choosingSource = false }, onChoose = { choosingSource = false; onMeasure(it) })
    }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ScreenHeader(metric.title, onBack, accent = metric.accent) {
            Button(
                onClick = { choosingSource = true },
                colors = ButtonDefaults.buttonColors(containerColor = metric.accent, contentColor = Color.White),
            ) { Text("+ Măsoară") }
        }
        ProfilePicker(state.profiles, selected, onSelectProfile, onAddProfile)
        if (permissionDenied) {
            Text("Permisiunea pentru senzor este necesară. Activați-o în setările aplicației și încercați din nou.", color = MaterialTheme.colorScheme.error)
        }

        GradientCard(metric.gradient) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(metric.averageLabel, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.weight(1f))
                IconBadge(metric.symbol, Color.White, onGradient = true, size = 40.dp, style = MaterialTheme.typography.titleMedium)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(average, style = MaterialTheme.typography.displayMedium, color = Color.White)
                Spacer(Modifier.width(6.dp))
                Text(metric.unit, style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.padding(bottom = 8.dp))
            }
            Text(
                "${state.countInPeriod} măsurători • ${start.format(romanianDate)} – ${end.format(romanianDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
        Spacer(Modifier.height(16.dp))

        SecondaryTabRow(
            selectedTabIndex = period.ordinal,
            containerColor = Color.Transparent,
            contentColor = metric.accent,
            indicator = {
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(period.ordinal, matchContentSize = false),
                    color = metric.accent,
                )
            },
        ) {
            Period.entries.forEach { item ->
                Tab(
                    selected = item == period,
                    onClick = { onPeriod(item) },
                    text = { Text(item.title) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onPrevious) { Text("‹", color = metric.accent, style = MaterialTheme.typography.titleLarge) }
                    Text("${start.format(romanianDate)} – ${end.format(romanianDate)}", textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onNext, enabled = state.canGoNext) { Text("›", color = if (state.canGoNext) metric.accent else MaterialTheme.colorScheme.outlineVariant, style = MaterialTheme.typography.titleLarge) }
                }
                Spacer(Modifier.height(16.dp))
                if (state.countInPeriod == 0) Text("Nu există măsurători în această perioadă.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                PulseChart(state.buckets, period, metric)
            }
        }
        if (readings.isNotEmpty()) {
            SectionLabel("Ultimele măsurători")
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    readings.take(5).forEach { reading -> ReadingRow(metric, reading) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(metric.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val readingTime = DateTimeFormatter.ofPattern("d MMM, HH:mm", romanian)

@Composable
private fun ReadingRow(metric: Metric, reading: Reading) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${reading.value} ${metric.unit}", style = MaterialTheme.typography.titleMedium, color = metric.accent)
            Text(
                reading.time.atZone(ZoneId.systemDefault()).format(readingTime),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusPill(reading.source.label, if (reading.source == Source.DEVICE) DeviceAccent else metric.accent)
    }
}

/** Alegerea sursei: senzorul telefonului (Samsung S10) sau dispozitivul VitalSense (ESP32). */
@Composable
private fun SourceDialog(metric: Metric, onDismiss: () -> Unit, onChoose: (Source) -> Unit) {
    val device = LocalAppContainer.current.vitalSense
    val connection by device.connectionState.collectAsStateWithLifecycle()
    val deviceConnected = connection is ConnectionState.Connected
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Măsoară ${metric.title.lowercase(romanian)} cu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SourceOption(
                    symbol = metric.symbol,
                    accent = metric.accent,
                    title = "Senzorul telefonului",
                    detail = "Senzorul de puls de pe spatele telefonului",
                    onClick = { onChoose(Source.PHONE) },
                )
                SourceOption(
                    symbol = "◉",
                    accent = DeviceAccent,
                    title = "Dispozitivul VitalSense",
                    detail = if (deviceConnected) "Conectat • senzor MAX30102" else "Neconectat • te ajutăm să-l conectezi",
                    onClick = { onChoose(Source.DEVICE) },
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anulează") } },
    )
}

@Composable
private fun SourceOption(symbol: String, accent: Color, title: String, detail: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.10f)),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(symbol, accent, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = accent)
        }
    }
}

