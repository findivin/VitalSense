package com.example.chs.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.ble.ConnectionState
import com.example.chs.data.ThemeMode
import com.example.chs.model.Profile
import com.example.chs.domain.Reminder
import com.example.chs.ui.components.IconBadge
import com.example.chs.ui.components.LoadingBox
import com.example.chs.ui.components.ProfilePicker
import com.example.chs.ui.components.RenameProfileDialog
import com.example.chs.ui.components.SectionLabel
import com.example.chs.ui.components.SurfaceCard
import com.example.chs.ui.theme.DeviceAccent

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    onOpenDevice: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    SettingsScreen(
        state = state,
        version = version,
        onTheme = viewModel::setTheme,
        onSelectProfile = viewModel::selectProfile,
        onAddProfile = viewModel::addProfile,
        onRenameProfile = viewModel::renameProfile,
        onOpenDevice = onOpenDevice,
        onDisconnect = viewModel::disconnectDevice,
        onUpdateReminder = viewModel::updateReminder,
        onRefreshReminders = viewModel::refreshReminders,
        onReplayOnboarding = { viewModel.replayOnboarding(onReplayOnboarding) },
        modifier = modifier,
    )
}

/** Setari: profil, tema, dispozitiv si informatii despre aplicatie. */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    version: String,
    onTheme: (ThemeMode) -> Unit,
    onSelectProfile: (Profile) -> Unit,
    onAddProfile: (String, Int?, String) -> Unit,
    onRenameProfile: (Profile, String) -> Unit,
    onOpenDevice: () -> Unit,
    onDisconnect: () -> Unit,
    onUpdateReminder: (Reminder?, Reminder?) -> Unit,
    onRefreshReminders: () -> Unit,
    onReplayOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = state.selected ?: return LoadingBox(modifier)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Setări", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(vertical = 8.dp))

        SectionLabel("Profil")
        SurfaceCard {
            Text(
                "Măsurătorile se salvează pe profilul selectat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ProfilePicker(state.profiles, selected, onSelectProfile, onAddProfile)
            var renaming by remember { mutableStateOf(false) }
            OutlinedButton(onClick = { renaming = true }) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Schimbă numele")
            }
            if (renaming) {
                RenameProfileDialog(
                    currentName = selected.name,
                    onDismiss = { renaming = false },
                    onRename = { name ->
                        onRenameProfile(selected, name)
                        renaming = false
                    },
                )
            }
        }

        ReminderSettings(state.reminders, onUpdateReminder, onRefreshReminders)

        SectionLabel("Aspect")
        SurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Palette, MaterialTheme.colorScheme.primary, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text("Temă", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = state.themeMode == mode,
                        onClick = { onTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                    ) { Text(mode.label, maxLines = 1) }
                }
            }
        }

        SectionLabel("Dispozitiv")
        SurfaceCard {
            val connected = state.device is ConnectionState.Connected
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Bluetooth, DeviceAccent, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("VitalSense (ESP32-C3)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (val d = state.device) {
                            is ConnectionState.Connected -> d.info ?: "Conectat"
                            is ConnectionState.Connecting -> "Se conectează..."
                            is ConnectionState.Reconnecting -> "Reconectare..."
                            ConnectionState.Scanning -> "Caută..."
                            is ConnectionState.Error -> d.message
                            ConnectionState.Idle -> "Neconectat"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenDevice) { Text("Gestionează conexiunea") }
                if (connected) {
                    TextButton(onClick = onDisconnect) { Text("Deconectează") }
                }
            }
        }

        SectionLabel("Despre")
        SurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Info, MaterialTheme.colorScheme.primary, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("VitalSense / CHS", style = MaterialTheme.typography.titleMedium)
                    Text("Versiunea $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Măsurătorile sunt salvate doar pe acest telefon. Valorile sunt orientative și nu înlocuiesc " +
                    "un dispozitiv medical sau un consult de specialitate.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onReplayOnboarding) {
                androidx.compose.material3.Icon(Icons.Rounded.Replay, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Reia ghidul de început")
            }
        }
    }
}
