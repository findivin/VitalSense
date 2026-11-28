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
import com.example.chs.ui.components.LivePulseChart

@Composable
fun PhonePulseRoute(viewModel: PhonePulseViewModel, onBack: () -> Unit, onSaved: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Daca aplicatia trece in fundal, oprim senzorul
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onHidden() }
    PhonePulseScreen(
        ui = state,
        onBack = onBack,
        onRetry = viewModel::start,
        onSave = { value -> viewModel.save(value, onSaved) },
        modifier = modifier,
    )
}

/** Masurarea pulsului cu senzorul telefonului (Samsung S10). */
@Composable
fun PhonePulseScreen(
    ui: PhonePulseUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSave: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = ui.measurement
    val listening = ui.listening
    val error = ui.error
    val noContact = ui.noContact
    val signalLost = ui.signalLost
    val progress = ui.progress
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader("Măsurare puls", onBack, accent = Metric.PULSE.accent)
        Spacer(Modifier.height(24.dp))
        val beatMillis = (60_000 / ((state as? MeasurementState.Measuring)?.current ?: 75)).coerceIn(300, 1500)
        val beat = rememberInfiniteTransition(label = "beat").animateFloat(
            initialValue = 1f, targetValue = if (listening) 1.18f else 1f,
            animationSpec = infiniteRepeatable(tween(beatMillis / 2), RepeatMode.Reverse), label = "scale"
        )
        HeroSymbol("♥", Metric.PULSE.gradient, Modifier.scale(beat.value))
        Spacer(Modifier.height(20.dp))
        Text(
            "Puneți degetul pe senzorul de puls de pe spatele telefonului. Nu apăsați prea tare și nu vă mișcați.",
            textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(24.dp))
        val currentError = error
        val current = state
        when {
            currentError != null -> {
                Text(currentError, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                if (ui.canRetry) {
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = Metric.PULSE.accent, contentColor = Color.White)) { Text("Încearcă din nou") }
                }
            }
            current is MeasurementState.Done -> {
                Text("${current.value} bpm", style = MaterialTheme.typography.displayMedium, color = Metric.PULSE.accent)
                Text(pulseCategory(current.value), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { onSave(current.value) }, colors = ButtonDefaults.buttonColors(containerColor = Metric.PULSE.accent, contentColor = Color.White)) { Text("Salvează") }
                    OutlinedButton(onClick = onRetry) { Text("Repetă") }
                }
            }
            current is MeasurementState.TimedOut -> {
                Text("Nu s-a detectat pulsul. Verificați poziția degetului și încercați din nou.", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = Metric.PULSE.accent, contentColor = Color.White)) { Text("Repetă") }
            }
            noContact -> Text("Puneți degetul pe senzor.", style = MaterialTheme.typography.bodyLarge)
            else -> {
                if (current is MeasurementState.Measuring) {
                    Text("${current.current} bpm", style = MaterialTheme.typography.displayMedium, color = Metric.PULSE.accent)
                    Spacer(Modifier.height(8.dp))
                }
                val label = when {
                    current is MeasurementState.Measuring -> "Se măsoară"
                    signalLost -> "Semnal pierdut. Țineți degetul nemișcat pe senzor"
                    else -> "Se detectează pulsul"
                }
                Text("$label... ${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    color = if (signalLost) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = Metric.PULSE.accent, trackColor = Metric.PULSE.accent.copy(alpha = 0.15f))
            }
        }
        Spacer(Modifier.height(28.dp))
        LivePulseChart(ui.liveSamples)
        Spacer(Modifier.height(16.dp))
        Text(Metric.PULSE.disclaimer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Puls in repaus la adulti: sub 60 e scazut, peste 100 e ridicat. */
fun pulseCategory(bpm: Int): String = when {
    bpm < 60 -> "Sub intervalul obișnuit în repaus (60–100 bpm)"
    bpm <= 100 -> "În intervalul obișnuit în repaus (60–100 bpm)"
    else -> "Peste intervalul obișnuit în repaus (60–100 bpm)"
}
