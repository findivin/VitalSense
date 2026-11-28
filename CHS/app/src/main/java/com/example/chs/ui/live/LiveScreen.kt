package com.example.chs.ui.live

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.ble.ConnectionState
import com.example.chs.ui.components.GradientCard
import com.example.chs.ui.components.SectionLabel
import com.example.chs.ui.components.StatusPill
import com.example.chs.ui.components.SurfaceCard
import com.example.chs.ui.components.TrendChart
import com.example.chs.ui.theme.ActivityAccent
import com.example.chs.ui.theme.DeviceAccent
import com.example.chs.ui.theme.DeviceGradient
import com.example.chs.ui.theme.PulseAccent

@Composable
fun LiveRoute(
    viewModel: LiveViewModel,
    onConnect: () -> Unit,
    onOpenPulse: () -> Unit,
    onOpenOxygen: () -> Unit,
    onOpenTemperature: () -> Unit,
    onOpenActivity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LiveScreen(state, onConnect, onOpenPulse, onOpenOxygen, onOpenTemperature, onOpenActivity, modifier)
}

/** Monitorizare live: valorile curente de la dispozitiv si pulsul din ultimele minute. */
@Composable
fun LiveScreen(
    state: LiveUiState,
    onConnect: () -> Unit,
    onOpenPulse: () -> Unit,
    onOpenOxygen: () -> Unit,
    onOpenTemperature: () -> Unit,
    onOpenActivity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Monitorizare live", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            when (state.connection) {
                is ConnectionState.Connected -> StatusPill("Live", ActivityAccent)
                is ConnectionState.Reconnecting -> StatusPill("Reconectare", MaterialTheme.colorScheme.error)
                else -> Unit
            }
        }
        Spacer(Modifier.height(8.dp))

        val vitals = state.vitals
        when {
            !state.connected -> ConnectDeviceCard(
                "Conectează dispozitivul VitalSense ca să vezi în timp real pulsul, SpO₂, temperatura pielii și activitatea.",
                onConnect,
            )
            vitals == null -> Text("Aștept primul pachet de date...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                LiveVitals(
                    v = vitals,
                    stale = state.connection is ConnectionState.Reconnecting,
                    onOpenPulse = onOpenPulse,
                    onOpenOxygen = onOpenOxygen,
                    onOpenTemperature = onOpenTemperature,
                    onOpenActivity = onOpenActivity,
                )
                SectionLabel("Puls în timp real")
                SurfaceCard {
                    TrendChart(state.pulseTrend, PulseAccent, minRange = 20f, emptyText = "Așază degetul pe senzor")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Ultimele ${state.pulseTrend.size} valori • pachete primite ${state.stats.received}, pierdute ${state.stats.lost}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "Valorile sunt estimări orientative, obținute cu senzori experimentali. " +
                "Nu reprezintă măsurători medicale și nu pot fi folosite pentru diagnostic.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Card afisat cand un ecran are nevoie de dispozitiv, dar acesta nu e conectat. */
@Composable
fun ConnectDeviceCard(text: String, onConnect: () -> Unit) {
    GradientCard(DeviceGradient) {
        Text("Dispozitivul nu este conectat", style = MaterialTheme.typography.titleLarge, color = Color.White)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onConnect,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = DeviceAccent),
        ) { Text("Conectează dispozitivul") }
    }
}
