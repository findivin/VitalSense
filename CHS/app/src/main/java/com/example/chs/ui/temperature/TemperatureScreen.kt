package com.example.chs.ui.temperature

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.domain.TemperatureSummary
import com.example.chs.domain.skinTemperatureLabel
import com.example.chs.ui.components.GradientCard
import com.example.chs.ui.components.IconBadge
import com.example.chs.ui.components.ScreenHeader
import com.example.chs.ui.components.SectionLabel
import com.example.chs.ui.components.StatCell
import com.example.chs.ui.components.StatusPill
import com.example.chs.ui.components.SurfaceCard
import com.example.chs.ui.components.TrendChart
import com.example.chs.ui.components.romanian
import com.example.chs.ui.live.ConnectDeviceCard
import com.example.chs.ui.theme.TempAccent
import com.example.chs.ui.theme.TempGradient
import kotlin.math.abs

@Composable
fun TemperatureRoute(viewModel: TemperatureViewModel, onBack: () -> Unit, onConnect: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TemperatureScreen(state, onBack, onConnect, modifier)
}

private fun celsius(value: Float?) = value?.let { String.format(romanian, "%.1f", it) } ?: "--"

/** Temperatura pielii masurata de DS18B20: valoarea curenta, evolutia si explicatii. */
@Composable
fun TemperatureScreen(state: TemperatureUiState, onBack: () -> Unit, onConnect: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ScreenHeader("Temperatura pielii", onBack, accent = TempAccent)
        Spacer(Modifier.height(8.dp))

        val summary = state.summary
        if (!state.connected && summary == null) {
            ConnectDeviceCard("Temperatura pielii este măsurată de senzorul DS18B20 al dispozitivului VitalSense.", onConnect)
        } else if (summary != null) {
            TemperatureContent(summary, state.trend)
        } else {
            Text("Aștept primul pachet de date...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionLabel("Despre temperatura pielii")
        SurfaceCard {
            Text(
                "Senzorul DS18B20 măsoară temperatura pielii, nu temperatura corpului. Pielea are de obicei " +
                    "30–36 °C și depinde de mediu, de circulație și de cât de bine stă senzorul pe piele.\n\n" +
                    "După ce așezi dispozitivul, așteaptă câteva minute până valoarea se stabilizează. " +
                    "Pentru a verifica dacă ai febră, folosește un termometru medical.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun TemperatureContent(summary: TemperatureSummary, trend: List<Float>) {
    if (!summary.sensorOk) {
        Text("Senzorul de temperatură nu răspunde. Verifică conexiunea DS18B20.", color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(12.dp))
    }
    GradientCard(TempGradient) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Acum", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.weight(1f))
            IconBadge(Icons.Rounded.Thermostat, Color.White, onGradient = true, size = 40.dp)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(celsius(summary.current), style = MaterialTheme.typography.displayMedium, color = Color.White)
            Spacer(Modifier.width(6.dp))
            Text("°C", style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.padding(bottom = 8.dp))
        }
        summary.current?.let {
            Text(skinTemperatureLabel(it), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        }
        Spacer(Modifier.height(12.dp))
        Row {
            StatusPill(if (summary.stable) "Stabilă" else "Se stabilizează...", Color.White, onGradient = true)
            summary.trendPerMinute?.let { trend ->
                Spacer(Modifier.width(8.dp))
                val arrow = when {
                    abs(trend) < 0.05f -> "→"
                    trend > 0 -> "↑"
                    else -> "↓"
                }
                StatusPill("$arrow ${String.format(romanian, "%.2f", abs(trend))} °C/min", Color.White, onGradient = true)
            }
        }
    }

    SectionLabel("În această sesiune")
    SurfaceCard {
        Row(Modifier.fillMaxWidth()) {
            StatCell("Minim", "${celsius(summary.min)} °C", TempAccent, Modifier.weight(1f))
            StatCell("Medie", "${celsius(summary.average)} °C", TempAccent, Modifier.weight(1f))
            StatCell("Maxim", "${celsius(summary.max)} °C", TempAccent, Modifier.weight(1f))
        }
    }

    SectionLabel("Evoluție (ultimele 10 minute)")
    SurfaceCard {
        TrendChart(trend, TempAccent, minRange = 1f, format = { String.format(romanian, "%.1f", it) })
    }
}
