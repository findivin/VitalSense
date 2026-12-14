package com.example.chs.ui.water

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chs.data.WaterLog
import com.example.chs.domain.*
import com.example.chs.ui.components.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal val waterGreen = Color(0xFF25BA65)
internal val waterBlue = Color(0xFF2699EA)
private val shortDate = DateTimeFormatter.ofPattern("d MMM", romanian)
private val month = DateTimeFormatter.ofPattern("MMM", romanian)

@Composable
internal fun WaterHistoryPanel(log: WaterLog, date: LocalDate, onOpenDay: (LocalDate) -> Unit) {
    var period by rememberSaveable { mutableStateOf(Period.DAYS) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable(period, page) { mutableStateOf<Int?>(null) }
    val history = remember(log.totals, date, period, page) { waterHistory(log.totals, date, period, page) }
    val start = history.buckets.first().start
    val end = history.buckets.last().end
    val focus = selected?.let { history.buckets[it] }
    val range = when {
        period == Period.MONTHS -> start.year.toString()
        start.year == end.year -> "${start.format(shortDate)} – ${end.format(romanianDate)}"
        else -> "${start.format(romanianDate)} – ${end.format(romanianDate)}"
    }
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Period.entries.forEach { p ->
            val active = period == p
            Box(Modifier.weight(1f).clip(CircleShape)
                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                .selectable(active, role = Role.Tab) { period = p; page = 0; selected = null }
                .heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                Text(p.title, style = MaterialTheme.typography.labelLarge,
                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    DateArrows(range, page > 0, { page++ }, { page-- })
    SurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Medie zilnică", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${history.average ?: "—"} ml", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            }
            IconBadge(Icons.Rounded.LocalDrink, waterBlue, size = 56.dp)
        }
        WaterChart(history, log.settings.goal, period, selected) { selected = if (selected == it) null else it }
        HorizontalDivider(Modifier.padding(vertical = 14.dp))
        if (focus == null) {
            val count = history.daysLogged
            Text(when (count) {
                0 -> "Nicio înregistrare în această perioadă."
                1 -> "Media include o singură zi cu înregistrări."
                else -> "Media include doar zilele cu înregistrări ($count)."
            }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val label = when (period) {
                Period.DAYS -> focus.start.format(romanianDate)
                Period.WEEKS -> "${focus.start.format(shortDate)} – ${focus.end.format(shortDate)}"
                Period.MONTHS -> focus.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", romanian))
            }
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(focus.average?.let { if (period == Period.DAYS) "$it ml" else "$it ml/zi" } ?: "Fără înregistrări")
            if (period == Period.DAYS) TextButton(onClick = { onOpenDay(focus.start) }) { Text("Deschide ziua") }
        }
    }
}

@Composable
internal fun DateArrows(label: String, canAdvance: Boolean, previous: () -> Unit, next: () -> Unit, onPick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center) {
        PeriodArrow(previous = true, onClick = previous)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (onPick != null) {
                FilledTonalButton(onClick = onPick) { Text(label) }
            } else Text(label, style = MaterialTheme.typography.titleSmall)
        }
        PeriodArrow(previous = false, onClick = next, enabled = canAdvance)
    }
}

@Composable
internal fun WaterChart(
    history: WaterHistory, goal: Int, period: Period = Period.DAYS,
    selected: Int? = null, onSelect: ((Int) -> Unit)? = null,
) {
    val max = maxOf(goal, history.buckets.maxOf { it.average ?: 0 })
    val height = if (onSelect == null) 88.dp else 184.dp
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val grid = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxWidth().height(height), verticalArrangement = Arrangement.SpaceBetween) {
                repeat(3) { HorizontalDivider(color = grid.copy(alpha = if (it == 0) 0.95f else 0.4f)) }
            }
            Row {
                history.buckets.forEachIndexed { index, bucket ->
                    val value = bucket.average ?: 0
                    val label = when (period) {
                        Period.DAYS, Period.WEEKS -> bucket.start.dayOfMonth.toString()
                        Period.MONTHS -> if (index % 2 == 0) bucket.start.format(month).take(3) else ""
                    }
                    val input = if (onSelect == null) Modifier else Modifier.selectable(selected == index) { onSelect(index) }
                    Column(Modifier.weight(1f).then(input).semantics(mergeDescendants = true) {
                        contentDescription = "${bucket.start.format(romanianDate)}, $value ml"
                    }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(height).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            if (value > 0) Box(Modifier.width(14.dp).height((height * (value.toFloat() / max)).coerceAtLeast(3.dp))
                                .background(if (selected == index) waterBlue else waterGreen, CircleShape))
                        }
                        Text(label, style = MaterialTheme.typography.labelSmall,
                            color = if (selected == index) MaterialTheme.colorScheme.primary else muted,
                            modifier = Modifier.padding(top = 6.dp), maxLines = 1)
                    }
                }
            }
        }
        Column(Modifier.padding(start = 8.dp).height(height), verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End) {
            Text(max.toString(), style = MaterialTheme.typography.labelSmall, color = muted)
            Text((max / 2).toString(), style = MaterialTheme.typography.labelSmall, color = muted)
            Text("0", style = MaterialTheme.typography.labelSmall, color = muted)
        }
    }
    if (onSelect == null) {
        Text(history.average?.let { "Medie zilnică • $it ml" } ?: "Nicio înregistrare în ultimele 7 zile",
            modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = muted)
    }
}
