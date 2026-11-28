package com.example.chs.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.ble.ActivityLevel
import com.example.chs.domain.ActivitySummary
import com.example.chs.ui.components.GradientCard
import com.example.chs.ui.components.IconBadge
import com.example.chs.ui.components.ScreenHeader
import com.example.chs.ui.components.SectionLabel
import com.example.chs.ui.components.StatusPill
import com.example.chs.ui.components.SurfaceCard
import com.example.chs.ui.components.TrendChart
import com.example.chs.ui.components.romanian
import com.example.chs.ui.live.ConnectDeviceCard
import com.example.chs.ui.theme.ActivityAccent
import com.example.chs.ui.theme.ActivityGradient
import com.example.chs.ui.theme.OxygenAccent
import com.example.chs.ui.theme.TempAccent
import kotlin.math.roundToInt

@Composable
fun ActivityRoute(viewModel: ActivityViewModel, onBack: () -> Unit, onConnect: () -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ActivityScreen(state, onBack, onConnect, modifier)
}

private fun ActivityLevel.color(): Color = when (this) {
    ActivityLevel.REST -> OxygenAccent
    ActivityLevel.LIGHT -> TempAccent
    ActivityLevel.ACTIVE -> ActivityAccent
}

private fun duration(seconds: Int): String =
    if (seconds < 60) "$seconds s" else "${seconds / 60} min ${seconds % 60} s"

/** Activitatea fizica masurata de accelerometrul MPU6500. */
@Composable
fun ActivityScreen(state: ActivityUiState, onBack: () -> Unit, onConnect: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ScreenHeader("Activitate", onBack, accent = ActivityAccent)
        Spacer(Modifier.height(8.dp))

        val summary = state.summary
        if (!state.connected && summary == null) {
            ConnectDeviceCard("Activitatea este măsurată de accelerometrul MPU6500 al dispozitivului VitalSense.", onConnect)
        } else if (summary != null) {
            ActivityContent(summary, state.trend)
        } else {
            Text("Aștept primul pachet de date...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionLabel("Cum se calculează")
        SurfaceCard {
            Text(
                "Accelerometrul MPU6500 măsoară cât de mult se mișcă dispozitivul. Intensitatea (RMS, în g) " +
                    "arată cât variază accelerația față de repaus; pe baza ei, dispozitivul încadrează mișcarea " +
                    "în Repaus, Ușor sau Activ.\n\n" +
                    "La pornire, ține dispozitivul nemișcat câteva secunde, ca să se calibreze.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ActivityContent(summary: ActivitySummary, trend: List<Float>) {
    if (!summary.sensorOk) {
        Text("Senzorul de mișcare nu răspunde. Verifică conexiunea MPU6500.", color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(12.dp))
    }
    GradientCard(ActivityGradient) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Acum", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.weight(1f))
            IconBadge(Icons.AutoMirrored.Rounded.DirectionsRun, Color.White, onGradient = true, size = 40.dp)
        }
        Text(summary.current?.label ?: "--", style = MaterialTheme.typography.displayMedium, color = Color.White)
        Spacer(Modifier.height(12.dp))
        Row {
            StatusPill("În mișcare ${(summary.movingShare * 100).roundToInt()}% din timp", Color.White, onGradient = true)
            if (!summary.calibrated) {
                Spacer(Modifier.width(8.dp))
                StatusPill("Se calibrează", Color.White, onGradient = true)
            }
        }
    }

    SectionLabel("Timp pe niveluri")
    SurfaceCard {
        val total = summary.totalSeconds.coerceAtLeast(1)
        ActivityLevel.entries.forEach { level ->
            val seconds = summary.secondsByLevel[level] ?: 0
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(level.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(72.dp))
                Box(
                    Modifier.weight(1f).height(12.dp).clip(CircleShape)
                        .background(level.color().copy(alpha = 0.15f))
                ) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(seconds / total.toFloat()).clip(CircleShape)
                            .background(level.color())
                    )
                }
                Text(
                    duration(seconds),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(88.dp).padding(start = 10.dp),
                )
            }
        }
    }

    SectionLabel("Intensitatea mișcării")
    SurfaceCard {
        TrendChart(trend, ActivityAccent, minRange = 0.05f, format = { String.format(romanian, "%.2f g", it) })
        summary.averageRms?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                "Medie: ${String.format(romanian, "%.3f", it)} g",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
