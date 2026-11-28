package com.example.chs.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.chs.domain.LightSample
import com.example.chs.domain.PpgSource
import com.example.chs.domain.SensorInfo
import com.example.chs.domain.findPpgSensors
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/** Senzorul nu exista sau nu a putut fi pornit; mesajul e pentru utilizator. */
class SensorException(message: String) : Exception(message)

/** Un eveniment de la senzorul de puls al telefonului. */
data class HeartRateEvent(val timestampNanos: Long, val bpm: Float, val accuracy: Int)

/** Lumina rosie / infrarosie bruta, pentru SpO2. */
sealed interface PpgEvent {
    data class Ir(val sample: LightSample) : PpgEvent
    data class Red(val sample: LightSample) : PpgEvent
    data class Both(val timestampNanos: Long, val ir: Float, val red: Float) : PpgEvent
}

/**
 * Sursa de date pentru senzorii telefonului (Samsung S10: senzorul MAX86915 de pe spate).
 * Transforma callback-urile SensorManager in Flow: inregistrarea are loc cand cineva
 * colecteaza, iar anularea colectarii opreste senzorul.
 */
class PhoneSensors(context: Context) {

    private val manager = context.getSystemService(SensorManager::class.java)

    val hasHeartRate: Boolean get() = manager.getDefaultSensor(Sensor.TYPE_HEART_RATE) != null

    val allSensors: List<SensorInfo> by lazy {
        manager.getSensorList(Sensor.TYPE_ALL).map { it.info() }
    }

    private val ppgSource: PpgSource<Sensor>? by lazy {
        findPpgSensors(manager.getSensorList(Sensor.TYPE_ALL)) { it.info() }
    }

    val hasPpg: Boolean get() = ppgSource != null

    /** Text pentru diagnostic: ce senzori folosim la SpO2. */
    val ppgDescription: String
        get() = when (val s = ppgSource) {
            is PpgSource.Separate -> "IR: ${s.ir.name}\nRED: ${s.red.name}"
            is PpgSource.Combined -> "IR+RED: ${s.sensor.name}"
            null -> "Niciun senzor PPG găsit"
        }

    fun heartRate(): Flow<HeartRateEvent> = callbackFlow {
        val sensor = manager.getDefaultSensor(Sensor.TYPE_HEART_RATE)
            ?: throw SensorException("Senzorul de puls nu este disponibil pe acest dispozitiv.")
        val listener = listener { event ->
            event.values.firstOrNull()?.let { trySend(HeartRateEvent(event.timestamp, it, event.accuracy)) }
        }
        if (!manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST)) {
            throw SensorException("Senzorul nu a putut fi pornit. Încercați din nou.")
        }
        awaitClose { manager.unregisterListener(listener) }
    }.buffer(Channel.UNLIMITED)

    fun ppg(): Flow<PpgEvent> = callbackFlow {
        val source = ppgSource ?: throw SensorException(
            "Senzorul de lumină roșie/infraroșie nu este accesibil aplicațiilor pe acest dispozitiv."
        )
        val listener = listener { event ->
            when (source) {
                is PpgSource.Separate -> when (event.sensor) {
                    source.ir -> event.values.firstOrNull()?.let { trySend(PpgEvent.Ir(LightSample(event.timestamp, it))) }
                    source.red -> event.values.firstOrNull()?.let { trySend(PpgEvent.Red(LightSample(event.timestamp, it))) }
                }
                is PpgSource.Combined -> if (event.values.size >= 2) {
                    trySend(PpgEvent.Both(event.timestamp, event.values[0], event.values[1]))
                }
            }
        }
        val sensors = when (source) {
            is PpgSource.Separate -> listOf(source.ir, source.red)
            is PpgSource.Combined -> listOf(source.sensor)
        }
        if (!sensors.all { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_FASTEST) }) {
            manager.unregisterListener(listener)
            throw SensorException("Senzorul de lumină roșie/infraroșie nu a putut fi pornit. Încercați din nou.")
        }
        awaitClose { manager.unregisterListener(listener) }
    }.buffer(Channel.UNLIMITED)

    private fun listener(onEvent: (SensorEvent) -> Unit) = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) = onEvent(event)
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private fun Sensor.info() = SensorInfo(name, stringType.orEmpty(), type)
}
