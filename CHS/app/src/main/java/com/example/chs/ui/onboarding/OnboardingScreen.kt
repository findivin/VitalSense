package com.example.chs.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.chs.ui.theme.DeviceGradient
import com.example.chs.ui.theme.HeroGradient
import com.example.chs.ui.theme.PulseGradient
import kotlinx.coroutines.launch

private data class OnboardingPage(val icon: ImageVector, val colors: List<Color>, val title: String, val text: String)

private val pages = listOf(
    OnboardingPage(
        Icons.Rounded.MonitorHeart, HeroGradient,
        "Bun venit la VitalSense",
        "Urmărește pulsul, oxigenul din sânge, temperatura pielii și activitatea, într-un singur loc.",
    ),
    OnboardingPage(
        Icons.Rounded.Bluetooth, DeviceGradient,
        "Două moduri de măsurare",
        "Cu senzorul de pe spatele telefonului sau cu dispozitivul VitalSense (ESP32 cu MAX30102, " +
            "DS18B20 și MPU6500), conectat prin Bluetooth.",
    ),
    OnboardingPage(
        Icons.Rounded.HealthAndSafety, PulseGradient,
        "Important de știut",
        "Valorile sunt orientative și nu înlocuiesc un dispozitiv medical. Măsurătorile rămân salvate doar pe telefonul tău.",
    ),
)

@Composable
fun OnboardingRoute(viewModel: OnboardingViewModel, onFinished: () -> Unit, modifier: Modifier = Modifier) {
    OnboardingScreen(onFinish = { viewModel.finish(onFinished) }, modifier = modifier)
}

/** Ghidul de inceput: trei pagini glisabile, afisat la prima pornire. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    Column(modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (!last) TextButton(onClick = onFinish) { Text("Sari peste") } else Spacer(Modifier.height(48.dp))
        }

        HorizontalPager(pager, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
            val page = pages[index]
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(
                    Modifier.size(168.dp)
                        .shadow(24.dp, CircleShape, ambientColor = page.colors.last(), spotColor = page.colors.last())
                        .clip(CircleShape)
                        .background(Brush.linearGradient(page.colors)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(page.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(84.dp))
                }
                Spacer(Modifier.height(40.dp))
                Text(page.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(
                    page.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center) {
            pages.indices.forEach { i ->
                val selected = i == pager.currentPage
                val width by animateDpAsState(if (selected) 24.dp else 8.dp, label = "dot")
                val color by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    label = "dotColor",
                )
                Box(Modifier.padding(horizontal = 4.dp).height(8.dp).size(width, 8.dp).clip(CircleShape).background(color))
            }
        }

        Button(
            onClick = { if (last) onFinish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(if (last) "Începe" else "Continuă", style = MaterialTheme.typography.titleMedium) }
    }
}
