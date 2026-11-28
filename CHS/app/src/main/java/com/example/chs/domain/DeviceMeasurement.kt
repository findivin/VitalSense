package com.example.chs.domain

import com.example.chs.ble.VitalsPacket
import com.example.chs.model.Metric
import kotlin.math.roundToInt

sealed interface DeviceMeasureState {
    /** Nu avem inca o valoare buna; [hint] spune utilizatorului ce sa faca. */
    data class Waiting(val hint: String, val progress: Float) : DeviceMeasureState
    data class Measuring(val current: Int, val progress: Float) : DeviceMeasureState
    data class Done(val value: Int) : DeviceMeasureState
    data object TimedOut : DeviceMeasureState
}

/**
 * O masuratoare de puls sau SpO2 facuta cu dispozitivul VitalSense.
 *
 * ESP32 trimite un pachet pe secunda. Pastram doar valorile marcate valide de firmware,
 * cu degetul pe senzor si semnal stabil; dupa [needed] valori, rezultatul este mediana lor
 * (mediana ignora o valoare izolata gresita). Daca in [maxPackets] pachete nu strangem
 * destule valori, masuratoarea expira.
 */
class DeviceMeasurement(
    private val metric: Metric,
    private val needed: Int = 10,
    private val maxPackets: Int = 60,
) {
    private val values = mutableListOf<Float>()
    private var packets = 0

    var state: DeviceMeasureState = DeviceMeasureState.Waiting("Așază degetul pe senzor", 0f)
        private set

    fun add(p: VitalsPacket): DeviceMeasureState {
        if (state is DeviceMeasureState.Done || state is DeviceMeasureState.TimedOut) return state
        packets++

        val value = validValue(p)
        if (value != null) values += value
        val progress = values.size / needed.toFloat()

        state = when {
            values.size >= needed -> DeviceMeasureState.Done(median(values.takeLast(needed)).roundToInt())
            packets >= maxPackets -> DeviceMeasureState.TimedOut
            value != null -> DeviceMeasureState.Measuring(value.roundToInt(), progress)
            else -> DeviceMeasureState.Waiting(hint(p), progress)
        }
        return state
    }

    private fun validValue(p: VitalsPacket): Float? {
        if (!p.pulseSensorOk || !p.fingerPresent || p.signalUnstable || p.saturated) return null
        return when (metric) {
            Metric.PULSE -> p.bpm?.takeIf { it in 30f..220f }
            Metric.OXYGEN -> p.spo2?.takeIf { it in 70f..100f }
        }
    }

    private fun hint(p: VitalsPacket): String = when {
        !p.pulseSensorOk -> "Senzorul MAX30102 nu răspunde"
        !p.fingerPresent -> "Așază degetul pe senzor"
        p.saturated -> "Apasă mai ușor"
        p.signalUnstable -> "Ține degetul nemișcat"
        else -> "Se detectează semnalul"
    }

    private fun median(list: List<Float>): Float {
        val sorted = list.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2f
    }
}
