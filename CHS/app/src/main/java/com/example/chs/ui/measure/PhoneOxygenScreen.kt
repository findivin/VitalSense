package com.example.chs.ui.measure

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.domain.MeasurementState
import com.example.chs.model.Metric
import com.example.chs.ui.components.HeroSymbol
import com.example.chs.ui.components.ScreenHeader
import com.example.chs.ui.components.accent
import com.example.chs.ui.components.gradient
import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.chs.domain.SensorInfo

@Composable
fun PhoneOxygenRoute(viewModel: PhoneOxygenViewModel, onBack: () -> Unit, onSaved: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onHidden() }
    PhoneOxygenScreen(
        ui = state,
        allSensors = viewModel.allSensors,
        usedSensors = viewModel.usedSensors,
        onBack = onBack,
        onRetry = viewModel::start,
        onSave = { value -> viewModel.save(value, onSaved) },
        modifier = modifier,
    )
}

/** Masurarea SpO2 cu senzorul de lumina rosie/infrarosie al telefonului. */
@Composable
fun PhoneOxygenScreen(
    ui: PhoneOxygenUiState,
    allSensors: List<SensorInfo>,
    usedSensors: String,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSave: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = ui.measurement
    val listening = ui.listening
    val error = ui.error
    val signalLost = ui.signalLost
    var showSensors by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader("Măsurare oxigen (SpO₂)", onBack, accent = Metric.OXYGEN.accent)
        Spacer(Modifier.height(24.dp))
        HeroSymbol("O₂", Metric.OXYGEN.gradient)
        Spacer(Modifier.height(20.dp))
        Text(
            "Acoperiți complet senzorul de pe spatele telefonului cu vârful degetului. Nu apăsați prea tare și nu vă mișcați.",
            textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(24.dp))
        val currentError = error
        val current = state
        when {
            currentError != null -> {
                Text(currentError, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                if (!listening && ui.canRetry) {
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = Metric.OXYGEN.accent, contentColor = Color.White)) { Text("Încearcă din nou") }
                }
            }
            current is MeasurementState.Done -> {
                Text("${current.value} %", style = MaterialTheme.typography.displayMedium, color = Metric.OXYGEN.accent)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onSave(current.value) }, colors = ButtonDefaults.buttonColors(containerColor = Metric.OXYGEN.accent, contentColor = Color.White)) { Text("Salvează") }
                    OutlinedButton(onClick = onRetry) { Text("Repetă") }
                }
            }
            current is MeasurementState.TimedOut -> {
                Text("Nu s-a obținut un semnal stabil. Verificați poziția degetului și încercați din nou.", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = Metric.OXYGEN.accent, contentColor = Color.White)) { Text("Repetă") }
            }
            current is MeasurementState.Measuring -> {
                Text("Se măsoară... ${(current.progress * 100).roundToInt()}%", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { current.progress }, modifier = Modifier.fillMaxWidth(), color = Metric.OXYGEN.accent, trackColor = Metric.OXYGEN.accent.copy(alpha = 0.15f))
                Spacer(Modifier.height(8.dp))
                Text("Valoare curentă: ~${current.current} %", style = MaterialTheme.typography.bodyMedium)
            }
            signalLost -> Text("Semnal pierdut. Țineți degetul nemișcat pe senzor.", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            else -> Text("Se așteaptă degetul pe senzor...", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(28.dp))
        WaveformChart(ui.wave)
        if (ui.diagnostics.isNotEmpty()) {
            Text(ui.diagnostics, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = { showSensors = !showSensors }) { Text("Senzori detectați (${allSensors.size}) ${if (showSensors) "▴" else "▾"}") }
        if (showSensors) {
            Text(usedSensors, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            allSensors.forEach {
                Text("${it.name} — ${it.stringType} (${it.type})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(Metric.OXYGEN.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun WaveformChart(points: List<Float>) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Text("Undă puls (lumină infraroșie)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        drawLine(gridColor, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 1.dp.toPx())
        if (points.size > 1) {
            val min = points.min()
            val max = points.max()
            val range = (max - min).takeIf { it > 0f } ?: 1f
            val inset = 6.dp.toPx()
            val height = size.height - 2 * inset
            val path = Path()
            points.forEachIndexed { index, value ->
                val x = size.width * index / (points.size - 1)
                val y = inset + height * (1f - (value - min) / range)
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, Metric.OXYGEN.accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
    Text("Ultimele 5 secunde", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

