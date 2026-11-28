package com.example.chs.domain

import com.example.chs.ble.ActivityLevel
import com.example.chs.ble.VitalsSample

/** Rezumatul temperaturii pielii din sesiunea live. */
data class TemperatureSummary(
    val current: Float?,
    val min: Float?,
    val max: Float?,
    val average: Float?,
    /** Variatia in °C pe minut din ultimele 5 minute; null daca sunt prea putine date. */
    val trendPerMinute: Float?,
    val stable: Boolean,
    val sensorOk: Boolean,
)

fun temperatureSummary(samples: List<VitalsSample>): TemperatureSummary {
    val last = samples.lastOrNull()?.packet
    val values = samples.mapNotNull { s -> s.packet.skinTemp?.let { s.timeMillis to it } }
    val trend = values.lastOrNull()?.let { (lastTime, lastValue) ->
        val window = values.filter { lastTime - it.first <= TREND_WINDOW_MS }
        val (firstTime, firstValue) = window.first()
        val minutes = (lastTime - firstTime) / 60_000f
        if (minutes >= 1f) (lastValue - firstValue) / minutes else null
    }
    return TemperatureSummary(
        current = last?.skinTemp,
        min = values.minOfOrNull { it.second },
        max = values.maxOfOrNull { it.second },
        average = values.takeIf { it.isNotEmpty() }?.map { it.second }?.average()?.toFloat(),
        trendPerMinute = trend,
        stable = last?.tempStable == true,
        sensorOk = last?.tempSensorOk == true,
    )
}

/**
 * Interpretare orientativa a temperaturii PIELII (nu a temperaturii corpului):
 * pielea are de obicei 30–36 °C, in functie de loc si de mediu.
 */
fun skinTemperatureLabel(celsius: Float): String = when {
    celsius < 30f -> "Piele rece (sub 30 °C)"
    celsius <= 36f -> "În intervalul obișnuit pentru piele (30–36 °C)"
    else -> "Piele caldă (peste 36 °C)"
}

/** Cat timp a petrecut utilizatorul la fiecare nivel de activitate in sesiunea live. */
data class ActivitySummary(
    val secondsByLevel: Map<ActivityLevel, Int>,
    val current: ActivityLevel?,
    val averageRms: Float?,
    val sensorOk: Boolean,
    val calibrated: Boolean,
) {
    val totalSeconds: Int get() = secondsByLevel.values.sum()

    /** Fractiunea de timp in miscare (Usor + Activ), intre 0 si 1. */
    val movingShare: Float
        get() = if (totalSeconds == 0) 0f
        else ((secondsByLevel[ActivityLevel.LIGHT] ?: 0) + (secondsByLevel[ActivityLevel.ACTIVE] ?: 0)) / totalSeconds.toFloat()
}

fun activitySummary(samples: List<VitalsSample>): ActivitySummary {
    val valid = samples.filter { it.packet.motionSensorOk }
    val seconds = ActivityLevel.entries.associateWith { 0 }.toMutableMap()
    // Fiecare pachet "acopera" timpul pana la urmatorul (maxim 5 s, ca o pauza de conexiune sa nu conteze)
    valid.zipWithNext().forEach { (a, b) ->
        val duration = ((b.timeMillis - a.timeMillis) / 1000).toInt().coerceIn(0, MAX_GAP_S)
        seconds[a.packet.activity] = seconds.getValue(a.packet.activity) + duration
    }
    val last = samples.lastOrNull()?.packet
    return ActivitySummary(
        secondsByLevel = seconds,
        current = last?.takeIf { it.motionSensorOk }?.activity,
        averageRms = valid.takeIf { it.isNotEmpty() }?.map { it.packet.activityRms }?.average()?.toFloat(),
        sensorOk = last?.motionSensorOk == true,
        calibrated = last?.motionCalibrated == true,
    )
}

private const val TREND_WINDOW_MS = 5 * 60_000L
private const val MAX_GAP_S = 5
