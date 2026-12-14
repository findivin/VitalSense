package com.example.chs.ui.components

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.example.chs.model.Metric
import com.example.chs.ui.theme.OxygenAccent
import com.example.chs.ui.theme.OxygenGradient
import com.example.chs.ui.theme.PulseAccent
import com.example.chs.ui.theme.PulseGradient

// Componente vizuale comune tuturor ecranelor

val Metric.accent: Color get() = if (this == Metric.OXYGEN) OxygenAccent else PulseAccent
val Metric.gradient: List<Color> get() = if (this == Metric.OXYGEN) OxygenGradient else PulseGradient
val Metric.symbol: String get() = if (this == Metric.OXYGEN) "O₂" else "♥"

/** Card cu fundal in gradient si text alb. */
@Composable
fun GradientCard(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Column(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = colors.last(), spotColor = colors.last())
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp),
        content = content,
    )
}

/** Cerc colorat cu un simbol in mijloc. */
@Composable
fun IconBadge(
    symbol: String,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    onGradient: Boolean = false,
    style: TextStyle = MaterialTheme.typography.titleLarge,
) {
    Box(
        modifier.size(size).clip(CircleShape)
            .background(if (onGradient) Color.White.copy(alpha = 0.22f) else accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = if (onGradient) Color.White else accent, style = style)
    }
}

/** Eticheta mica, rotunjita (ex: "Conectat"). */
@Composable
fun StatusPill(text: String, color: Color, onGradient: Boolean = false) {
    Row(
        Modifier.clip(CircleShape)
            .background(if (onGradient) Color.White.copy(alpha = 0.22f) else color.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(if (onGradient) Color.White else color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (onGradient) Color.White else color)
    }
}

/** Antet de ecran: buton rotund "inapoi", titlu si o actiune optionala in dreapta. */
@Composable
fun ScreenHeader(
    title: String,
    onBack: () -> Unit,
    accent: Color = MaterialTheme.colorScheme.primary,
    action: @Composable () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(44.dp).background(accent.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ChevronLeft, "Înapoi", Modifier.size(28.dp), tint = accent)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).padding(end = 4.dp).semantics { heading() })
        action()
    }
}

/** Antetul rămâne accesibil când se derulează conținutul. */
@Composable
fun DetailScreen(
    title: String,
    onBack: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader(title, onBack, accent, action)
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

@Composable
fun ForwardIcon(tint: Color) {
    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tint)
}

@Composable
fun PeriodArrow(previous: Boolean, onClick: () -> Unit, enabled: Boolean = true, tint: Color = MaterialTheme.colorScheme.onSurface) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            if (previous) Icons.Rounded.ChevronLeft else Icons.Rounded.ChevronRight,
            if (previous) "Perioada anterioară" else "Perioada următoare",
            tint = if (enabled) tint else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        )
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 10.dp),
    )
}

/** Cerc mare in gradient, pentru ecranele de masurare. */
@Composable
fun HeroSymbol(symbol: String, colors: List<Color>, modifier: Modifier = Modifier) {
    Box(
        modifier.size(132.dp)
            .shadow(16.dp, CircleShape, ambientColor = colors.last(), spotColor = colors.last())
            .clip(CircleShape)
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Color.White, style = MaterialTheme.typography.displayMedium)
    }
}

val romanian: Locale = Locale.forLanguageTag("ro-RO")
val romanianDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", romanian)

/** Afisat cat timp datele se incarca din baza de date (de obicei cateva milisecunde). */
@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/** Ca [IconBadge], dar cu o iconita Material in loc de text. */
@Composable
fun IconBadge(
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    onGradient: Boolean = false,
) {
    Box(
        modifier.size(size).clip(CircleShape)
            .background(if (onGradient) Color.White.copy(alpha = 0.22f) else accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (onGradient) Color.White else accent, modifier = Modifier.size(size * 0.5f))
    }
}

/** Card alb cu colturi mari, folosit pentru continut obisnuit. */
@Composable
fun SurfaceCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = colors, elevation = elevation) {
            Column(Modifier.padding(16.dp), content = content)
        }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = colors, elevation = elevation) {
            Column(Modifier.padding(16.dp), content = content)
        }
    }
}

/** O valoare mica cu eticheta (ex: "Min 31,2 °C"). */
@Composable
fun StatCell(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = accent)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
