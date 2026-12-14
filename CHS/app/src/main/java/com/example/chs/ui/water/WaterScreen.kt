package com.example.chs.ui.water

import android.app.DatePickerDialog
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.chs.data.WaterLog
import com.example.chs.data.local.WaterEntry
import com.example.chs.domain.waterHistory
import com.example.chs.ui.components.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun WaterCard(log: WaterLog, onClick: () -> Unit) {
    SurfaceCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.WaterDrop, waterBlue)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Apă", style = MaterialTheme.typography.titleMedium)
                Text("${log.todayMl} / ${log.settings.goal} ml", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ForwardIcon(MaterialTheme.colorScheme.onSurfaceVariant)
        }
        WaterProgress(log.todayMl, log.settings.goal)
    }
}

@Composable
private fun WaterProgress(total: Int, goal: Int) {
    val progress by animateFloatAsState((total.toFloat() / goal).coerceIn(0f, 1f), label = "Progres apă")
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.padding(top = 14.dp).fillMaxWidth().height(9.dp),
        color = waterGreen, trackColor = MaterialTheme.colorScheme.surfaceVariant,
        gapSize = 0.dp, drawStopIndicator = {},
    )
}

@Composable
fun WaterRoute(viewModel: WaterViewModel, onBack: () -> Unit) {
    val data by viewModel.state.collectAsStateWithLifecycle()
    val state = data ?: return LoadingBox()
    val log = state.log
    val settings = log.settings
    var history by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var editingGoal by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val context = LocalContext.current
    val close = { if (history) history = false else onBack() }
    val dailyScroll = rememberScrollState()
    BackHandler(enabled = history) { history = false }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader("Apă", close, waterBlue) {
            if (!history) {
                IconButton(onClick = { history = true }) { Icon(Icons.Rounded.BarChart, "Istoric apă") }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Opțiuni apă") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Partajare") }, onClick = {
                            menu = false
                            val text = "Apă • ${state.day.format(romanianDate)}\n${state.total} ml din ${settings.goal} ml"
                            val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                            context.startActivity(Intent.createChooser(share, "Partajare"))
                        })
                        DropdownMenuItem(text = { Text("Setare obiectiv") }, onClick = { menu = false; editingGoal = true })
                        DropdownMenuItem(text = { Text("Dimensiunea cănii") }, onClick = { menu = false; editingGoal = false })
                    }
                }
            }
        }
        if (history) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
                WaterHistoryPanel(log, state.day) { viewModel.select(it); history = false }
            }
        } else {
            Column(Modifier.verticalScroll(dailyScroll).padding(bottom = 20.dp)) {
                DailyWaterPanel(state, viewModel::select, viewModel::add, viewModel::remove) { history = true }
            }
        }
    }
    editingGoal?.let { goal ->
        AmountDialog(goal, if (goal) settings.goal else settings.cup, { editingGoal = null }) { amount ->
            viewModel.save(if (goal) settings.copy(goal = amount) else settings.copy(cup = amount))
            editingGoal = null
        }
    }
}

@Composable
private fun DailyWaterPanel(
    state: WaterState, select: (LocalDate) -> Unit, add: () -> Unit,
    remove: (WaterEntry) -> Unit, showHistory: () -> Unit,
) {
    val context = LocalContext.current
    val day = state.day
    val log = state.log
    val goal = log.settings.goal
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val recent = remember(log.totals, day) { waterHistory(log.totals, day) }
    val date = if (day == log.today) "Astăzi" else day.format(DateTimeFormatter.ofPattern("EEE, d MMM", romanian))
    DateArrows(date, day < log.today, { select(day.minusDays(1)) }, { select(day.plusDays(1)) }) {
        DatePickerDialog(context, { _, y, m, d -> select(LocalDate.of(y, m + 1, d)) },
            day.year, day.monthValue - 1, day.dayOfMonth).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${state.total}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
                Text("ml", style = MaterialTheme.typography.titleMedium, color = muted)
            }
            FilledTonalButton(onClick = add, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("+ ${log.settings.cup} ml", style = MaterialTheme.typography.titleMedium)
            }
        }
        WaterProgress(state.total, goal)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (state.total >= goal) "Obiectiv atins" else "0", color = muted,
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.Flag, null, tint = muted, modifier = Modifier.size(16.dp))
            Text(" $goal ml", style = MaterialTheme.typography.labelLarge, color = muted)
        }
    }

    if (state.entries.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        var pending by remember(day) { mutableStateOf<WaterEntry?>(null) }
        SurfaceCard {
            state.entries.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${entry.ml} ml", style = MaterialTheme.typography.titleMedium)
                        Text(entry.clock(), color = muted, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { pending = entry }) {
                        Icon(Icons.Rounded.DeleteOutline, "Șterge paharul de la ${entry.clock()}", tint = muted)
                    }
                }
            }
        }
        pending?.let { entry ->
            AlertDialog(onDismissRequest = { pending = null },
                title = { Text("Ștergi această înregistrare?") },
                text = { Text("${entry.ml} ml • ${entry.clock()}") },
                confirmButton = { TextButton(onClick = { remove(entry); pending = null }) { Text("Șterge") } },
                dismissButton = { TextButton(onClick = { pending = null }) { Text("Anulează") } })
        }
    }
    Spacer(Modifier.height(14.dp))
    SurfaceCard(onClick = showHistory) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Aport de apă în ultimele 7 zile", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            ForwardIcon(muted)
        }
        WaterChart(recent, goal)
    }
}

private fun WaterEntry.clock() = String.format(romanian, "%02d:%02d", minute / 60, minute % 60)

@Composable
private fun AmountDialog(goal: Boolean, current: Int, dismiss: () -> Unit, save: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current.toString()) }
    val max = if (goal) 20000 else 5000
    val amount = text.toIntOrNull()?.takeIf { it in 1..max }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (goal) "Obiectiv zilnic" else "Dimensiunea cănii") },
        text = {
            OutlinedTextField(text, { if (it.length <= 5 && it.all(Char::isDigit)) text = it },
                label = { Text("Cantitate") }, suffix = { Text("ml") },
                singleLine = true, isError = amount == null,
                supportingText = { if (amount == null) Text("Introdu o valoare între 1 și $max ml.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = { TextButton(enabled = amount != null, onClick = { amount?.let(save) }) { Text("Salvează") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Anulează") } },
    )
}
