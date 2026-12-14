package com.example.chs.ui.settings

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.chs.domain.Reminder
import com.example.chs.model.Metric
import com.example.chs.reminders.REMINDER_CHANNEL
import com.example.chs.reminders.notificationsAllowed
import com.example.chs.ui.components.*

@Composable
internal fun ReminderSettings(
    reminders: List<Reminder>,
    update: (Reminder?, Reminder?) -> Unit,
    refresh: () -> Unit,
) {
    val context = LocalContext.current
    val alarms = remember(context) { context.getSystemService(AlarmManager::class.java) }
    var allowed by remember { mutableStateOf(context.notificationsAllowed()) }
    var exact by remember { mutableStateOf(alarms.canScheduleExactAlarms()) }
    var editing by rememberSaveable { mutableStateOf<Metric?>(null) }
    var minute by rememberSaveable { mutableStateOf<Int?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = context.notificationsAllowed()
    }
    LifecycleResumeEffect(Unit) {
        allowed = context.notificationsAllowed()
        val current = alarms.canScheduleExactAlarms()
        if (current != exact) refresh()
        exact = current
        onPauseOrDispose { }
    }

    fun save(old: Reminder?, new: Reminder?) {
        update(old, new)
        if (new?.enabled == true && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    SectionLabel("Notificări")
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Notifications, MaterialTheme.colorScheme.primary, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Text("Mementouri zilnice", style = MaterialTheme.typography.titleMedium)
        }
        Text("Alege orele la care să primești notificări. Programul este comun tuturor profilurilor.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 10.dp))
        Metric.entries.forEach { metric ->
            val times = reminders.filter { it.metric == metric }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(metric.symbol, metric.accent, size = 36.dp, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.width(10.dp))
                Text(metric.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { minute = null; editing = metric },
                    modifier = Modifier.semantics { contentDescription = "Adaugă oră pentru ${metric.title}" }) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Text(" Adaugă")
                }
            }
            times.forEach { item ->
                val label = item.time.toString()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clickable(onClickLabel = "Modifică ora") {
                        minute = item.minute
                        editing = metric
                    }.padding(vertical = 10.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        val tint = if (item.enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        Icon(Icons.Rounded.Schedule, null, tint = tint, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(18.dp))
                        Text(label, style = MaterialTheme.typography.titleLarge, color = tint)
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = item.enabled, onCheckedChange = { save(item, item.copy(enabled = it)) },
                        modifier = Modifier.semantics { contentDescription = "${metric.title}, $label" })
                }
            }
        }
        if (reminders.any { it.enabled }) {
            when {
                !allowed -> {
                    Text("Notificările sunt blocate. Permite-le în setările telefonului pentru a primi mementouri.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { context.openNotificationSettings() }) { Text("Setări notificări") }
                }
                !exact -> {
                    Text("Android poate întârzia mementourile. Pentru ora exactă, permite alarmele în setările telefonului.",
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = {
                        context.openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            "package:${context.packageName}".toUri()))
                    }) { Text("Alarme și mementouri") }
                }
                else -> Text("Atinge o oră pentru a o modifica sau șterge.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    editing?.let { metric ->
        val old = reminders.firstOrNull { it.metric == metric && it.minute == minute }
        ReminderTimeDialog(metric, old, reminders, onDismiss = { editing = null }, onSave = {
            save(old, it)
            editing = null
        })
    }
}

private fun Context.openNotificationSettings() {
    val manager = getSystemService(NotificationManager::class.java)
    val channelBlocked = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(REMINDER_CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE
    val action = if (channelBlocked) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS else Settings.ACTION_APP_NOTIFICATION_SETTINGS
    openSettings(Intent(action).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, REMINDER_CHANNEL))
}

private fun Context.openSettings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(
    metric: Metric, old: Reminder?, reminders: List<Reminder>,
    onDismiss: () -> Unit, onSave: (Reminder?) -> Unit,
) {
    val initial = old?.minute ?: if (metric == Metric.PULSE) 480 else 540
    val picker = rememberTimePickerState(initial / 60, initial % 60, is24Hour = true)
    var dial by rememberSaveable { mutableStateOf(false) }
    val minute = picker.hour * 60 + picker.minute
    val duplicate = reminders.any { it.metric == metric && it.minute == minute && it != old }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(metric.title) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())) {
                Text("În fiecare zi la ora", modifier = Modifier.padding(bottom = 16.dp))
                if (dial) TimePicker(picker) else TimeInput(picker)
                if (duplicate) Text("Această oră este deja în listă.", color = MaterialTheme.colorScheme.error)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { dial = !dial }) {
                        if (dial) Icon(Icons.Rounded.Keyboard, "Introdu ora de la tastatură")
                        else Icon(Icons.Rounded.Schedule, "Alege ora pe cadran")
                    }
                    Spacer(Modifier.weight(1f))
                    if (old != null) TextButton(onClick = { onSave(null) }) {
                        Text("Șterge", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !duplicate, onClick = {
                onSave(Reminder(metric, minute, old?.enabled ?: true))
            }) { Text("Salvează") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anulează") } },
    )
}
