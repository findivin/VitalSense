package com.example.chs.ui.device

import com.example.chs.ble.ConnectionState
import com.example.chs.ble.FoundDevice
import com.example.chs.ble.LinkStats
import com.example.chs.ble.VitalSenseBleClient
import com.example.chs.ble.VitalsPacket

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ButtonDefaults
import com.example.chs.ui.components.GradientCard
import com.example.chs.ui.components.IconBadge
import com.example.chs.ui.components.SurfaceCard
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorHeart
import com.example.chs.ui.components.ScreenHeader
import com.example.chs.ui.components.StatusPill
import com.example.chs.ui.theme.ActivityAccent
import com.example.chs.ui.theme.DeviceAccent
import com.example.chs.ui.theme.DeviceGradient
import com.example.chs.ui.theme.OxygenAccent
import com.example.chs.ui.theme.PulseAccent
import com.example.chs.ui.theme.TempAccent
import java.util.Locale

@Composable
fun DeviceScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    viewModel: DeviceViewModel,
    onOpenLive: () -> Unit = {},
) {
    val state by viewModel.connectionState.collectAsStateWithLifecycle()
    val devices by viewModel.foundDevices.collectAsStateWithLifecycle()
    val vitals by viewModel.latestVitals.collectAsStateWithLifecycle()
    val stats by viewModel.linkStats.collectAsStateWithLifecycle()

    var hasPermissions by remember { mutableStateOf(viewModel.hasPermissions()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPermissions = result.values.all { it }
        if (hasPermissions) viewModel.scan()
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ScreenHeader("Dispozitiv VitalSense", onBack, accent = DeviceAccent)
        Spacer(Modifier.height(8.dp))

        if (!hasPermissions) {
            InfoCard(
                title = "Permisiune Bluetooth",
                text = "Aplicația are nevoie de acces la Bluetooth ca să găsească dispozitivul " +
                    "VitalSense și să primească datele de la senzori. Nu folosește locația.",
            ) {
                Button(
                    onClick = { permissionLauncher.launch(VitalSenseBleClient.REQUIRED_PERMISSIONS) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = DeviceAccent),
                ) {
                    Text("Permite Bluetooth")
                }
            }
            return@Column
        }

        StatusCard(
            state = state,
            stats = stats,
            onScan = viewModel::scan,
            onDisconnect = viewModel::disconnect,
        )
        Spacer(Modifier.height(12.dp))

        when (state) {
            is ConnectionState.Connected, is ConnectionState.Reconnecting -> {
                SurfaceCard(onClick = onOpenLive) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.MonitorHeart, DeviceAccent)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Monitorizare live", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (vitals == null) "Aștept primul pachet de date..." else "Puls, SpO₂, temperatură și activitate",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text("›", style = MaterialTheme.typography.headlineSmall, color = DeviceAccent)
                    }
                }
            }
            else -> DeviceList(devices, scanning = state == ConnectionState.Scanning, onConnect = viewModel::connect)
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

// ---------------------------------------------------------------------------
// Stare conexiune
// ---------------------------------------------------------------------------

@Composable
private fun StatusCard(
    state: ConnectionState,
    stats: LinkStats,
    onScan: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val (title, detail) = when (state) {
        ConnectionState.Idle -> "Neconectat" to "Apasă Caută ca să găsești dispozitivul."
        ConnectionState.Scanning -> "Caut dispozitive..." to "Ține ESP32 pornit și aproape de telefon."
        is ConnectionState.Connecting -> "Mă conectez..." to state.address
        is ConnectionState.Connected -> "Conectat" to (state.info ?: state.address)
        is ConnectionState.Reconnecting -> "Conexiune pierdută" to "Reîncerc (încercarea ${state.attempt})..."
        is ConnectionState.Error -> "Eroare" to state.message
    }

    val busy = state == ConnectionState.Scanning ||
        state is ConnectionState.Connecting || state is ConnectionState.Reconnecting

    val colors = when (state) {
        is ConnectionState.Connected -> listOf(Color(0xFF11998E), Color(0xFF38EF7D))
        is ConnectionState.Error -> listOf(Color(0xFFE53958), Color(0xFFFF8A65))
        else -> DeviceGradient
    }

    GradientCard(colors) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (busy) CircularProgressIndicator(Modifier.size(48.dp), color = Color.White, strokeWidth = 3.dp)
                IconBadge("◉", Color.White, onGradient = true, size = 40.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }

        if (state is ConnectionState.Connected || state is ConnectionState.Reconnecting) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill("${stats.received} primite", Color.White, onGradient = true)
                StatusPill("${stats.lost} pierdute", Color.White, onGradient = true)
            }
        }

        Spacer(Modifier.height(16.dp))

        val buttonColors = ButtonDefaults.buttonColors(
            containerColor = Color.White,
            contentColor = colors.first(),
            disabledContainerColor = Color.White.copy(alpha = 0.4f),
            disabledContentColor = Color.White,
        )
        when (state) {
            is ConnectionState.Connected, is ConnectionState.Reconnecting, is ConnectionState.Connecting ->
                OutlinedButton(
                    onClick = onDisconnect,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                ) { Text("Deconectează") }
            else ->
                Button(onClick = onScan, enabled = state != ConnectionState.Scanning, colors = buttonColors) {
                    Text(if (state == ConnectionState.Scanning) "Se caută..." else "Caută dispozitive")
                }
        }
    }
}

@Composable
private fun DeviceList(devices: List<FoundDevice>, scanning: Boolean, onConnect: (FoundDevice) -> Unit) {
    if (devices.isEmpty()) {
        if (!scanning) Text("Niciun dispozitiv găsit încă.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    devices.forEach { device ->
        Card(
            onClick = { onConnect(device) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge("◉", DeviceAccent)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(device.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${device.address} • ${signalLabel(device.rssi)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("Conectează ›", color = DeviceAccent, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun signalLabel(rssi: Int): String = when {
    rssi >= -60 -> "semnal excelent"
    rssi >= -75 -> "semnal bun"
    else -> "semnal slab"
} + " ($rssi dBm)"

@Composable
private fun InfoCard(title: String, text: String, action: @Composable () -> Unit) {
    GradientCard(DeviceGradient) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
        Spacer(Modifier.height(16.dp))
        action()
    }
}
