package com.example.chs.ui.measure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.ui.components.GradientCard
import com.example.chs.ui.components.HeroSymbol
import com.example.chs.model.Metric
import com.example.chs.domain.DeviceMeasureState
import com.example.chs.ui.components.ScreenHeader
import com.example.chs.ui.components.StatusPill
import com.example.chs.ui.components.accent
import com.example.chs.ui.components.gradient
import com.example.chs.ui.components.symbol
import com.example.chs.ui.theme.DeviceAccent
import com.example.chs.ui.theme.DeviceGradient
import kotlin.math.roundToInt

@Composable
fun DeviceMeasurementRoute(
    viewModel: DeviceMeasurementViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onOpenDevice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connected by viewModel.connected.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    DeviceMeasurementScreen(
        metric = viewModel.metric,
        connected = connected,
        state = state,
        onBack = onBack,
        onRetry = viewModel::start,
        onSave = { value -> viewModel.save(value, onSaved) },
        onOpenDevice = onOpenDevice,
        modifier = modifier,
    )
}

/** Masurare de puls sau SpO2 cu dispozitivul VitalSense (ESP32 + MAX30102). */
@Composable
fun DeviceMeasurementScreen(
    metric: Metric,
    connected: Boolean,
    state: DeviceMeasureState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSave: (Int) -> Unit,
    onOpenDevice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ScreenHeader("${metric.title} • VitalSense", onBack, accent = metric.accent)
        Spacer(Modifier.height(16.dp))

        if (!connected) {
            GradientCard(DeviceGradient) {
                Text("Dispozitivul nu este conectat", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Pornește dispozitivul VitalSense și conectează-l prin Bluetooth, apoi revino aici.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onOpenDevice,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = DeviceAccent),
                ) { Text("Conectează dispozitivul") }
            }
            return@Column
        }

        StatusPill("Conectat la VitalSense", metric.accent)
        Spacer(Modifier.height(24.dp))
        HeroSymbol(metric.symbol, metric.gradient)
        Spacer(Modifier.height(20.dp))
        Text(
            "Așază degetul pe senzorul MAX30102 al dispozitivului. Nu apăsa prea tare și nu te mișca.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(24.dp))

        val saveColors = ButtonDefaults.buttonColors(containerColor = metric.accent, contentColor = Color.White)
        when (val s = state) {
            is DeviceMeasureState.Done -> {
                Text("${s.value} ${metric.unit}", style = MaterialTheme.typography.displayMedium, color = metric.accent)
                if (metric == Metric.PULSE) {
                    Text(pulseCategory(s.value), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onSave(s.value) }, colors = saveColors) { Text("Salvează") }
                    OutlinedButton(onClick = onRetry) { Text("Repetă") }
                }
            }
            DeviceMeasureState.TimedOut -> {
                Text(
                    "Nu s-a obținut un semnal stabil. Verifică poziția degetului și încearcă din nou.",
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onRetry, colors = saveColors) { Text("Repetă") }
            }
            is DeviceMeasureState.Measuring -> Progress(metric, "~${s.current} ${metric.unit}", "Se măsoară", s.progress)
            is DeviceMeasureState.Waiting -> Progress(metric, null, s.hint, s.progress)
        }

        Spacer(Modifier.height(24.dp))
        Text(metric.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Progress(metric: Metric, value: String?, label: String, progress: Float) {
    if (value != null) {
        Text(value, style = MaterialTheme.typography.displayMedium, color = metric.accent)
        Spacer(Modifier.height(8.dp))
    }
    Text("$label... ${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth(),
        color = metric.accent,
        trackColor = metric.accent.copy(alpha = 0.15f),
    )
}
