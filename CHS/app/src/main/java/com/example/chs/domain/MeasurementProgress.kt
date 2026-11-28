package com.example.chs.domain

import java.util.Locale
import kotlin.math.exp

private const val DETECT_SHARE = 0.3f
private const val DETECT_TIME_CONSTANT_SECONDS = 4.0

/**
 * O singura bara de progres pentru toata masurarea pulsului, ca in Samsung Health.
 * Cat timp senzorul cauta pulsul (fara bpm), bara urca spre 30 % in timp;
 * apoi progresul masurarii stabile umple restul de 70 %.
 */
fun pulseProgress(detectingNanos: Long?, measuring: Float?): Float = when {
    measuring != null -> DETECT_SHARE + (1f - DETECT_SHARE) * measuring.coerceIn(0f, 1f)
    detectingNanos != null -> (DETECT_SHARE * (1 - exp(-detectingNanos / 1e9 / DETECT_TIME_CONSTANT_SECONDS))).toFloat()
    else -> 0f
}

/** Text de diagnostic pentru semnalul PPG: numar de esantioane, frecventa, R si PI. */
fun describeSignal(samples: List<PpgSample>, estimate: Spo2Estimate?): String {
    if (samples.size < 2) return ""
    val seconds = (samples.last().timestampNanos - samples.first().timestampNanos) / 1e9
    val rate = if (seconds > 0) (samples.size - 1) / seconds else 0.0
    val base = String.format(Locale.US, "%d eșantioane • %.0f Hz", samples.size, rate)
    return if (estimate == null) base else base + String.format(Locale.US, " • R = %.2f • PI = %.2f%%", estimate.ratio, estimate.perfusionIndex * 100)
}
