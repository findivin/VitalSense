package com.example.chs.ui.measure

import android.hardware.SensorManager
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.data.MeasurementRepository
import com.example.chs.domain.MeasurementSession
import com.example.chs.domain.MeasurementState
import com.example.chs.domain.pulseProgress
import com.example.chs.model.Metric
import com.example.chs.model.Source
import com.example.chs.sensors.HeartRateEvent
import com.example.chs.sensors.PhoneSensors
import com.example.chs.ui.components.LivePulseSample
import com.example.chs.ui.components.addLiveSample
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class PhonePulseUiState(
    val measurement: MeasurementState = MeasurementState.WaitingForFinger,
    val progress: Float = 0f,
    val listening: Boolean = false,
    /** Pana cand senzorul raporteaza contact, cerem utilizatorului sa puna degetul. */
    val noContact: Boolean = true,
    val signalLost: Boolean = false,
    val error: String? = null,
    val canRetry: Boolean = true,
    val liveSamples: List<LivePulseSample> = emptyList(),
)

/** Masurarea pulsului cu senzorul telefonului. Ecranul doar afiseaza [state]. */
class PhonePulseViewModel(
    private val sensors: PhoneSensors,
    private val measurements: MeasurementRepository,
    private val clock: () -> Long = SystemClock::elapsedRealtimeNanos,
) : ViewModel() {

    private val _state = MutableStateFlow(PhonePulseUiState())
    val state: StateFlow<PhonePulseUiState> = _state.asStateFlow()

    private val session = MeasurementSession(requiredNanos = 10_000_000_000L)
    private var job: Job? = null

    private var latestBpm: Int? = null
    private var latestAt = 0L
    private var contactSince: Long? = null
    private var lastContactAt = 0L

    init { start() }

    fun start() {
        job?.cancel()
        session.reset()
        latestBpm = null
        contactSince = null
        lastContactAt = 0L
        _state.value = PhonePulseUiState()

        if (!sensors.hasHeartRate) {
            _state.update { it.copy(error = "Senzorul de puls nu este disponibil pe acest dispozitiv.", canRetry = false) }
            return
        }

        job = viewModelScope.launch {
            _state.update { it.copy(listening = true) }
            val collector = launch {
                sensors.heartRate()
                    .catch { e -> _state.update { it.copy(error = e.message) } }
                    .collect(::onEvent)
            }
            // La fiecare 0,5 s actualizam sesiunea; ne oprim cand avem rezultat
            while (isActive && collector.isActive) {
                delay(TICK_MS)
                if (tick()) break
            }
            collector.cancel()
            _state.update { it.copy(listening = false) }
        }
    }

    /** Aplicatia a trecut in fundal: oprim senzorul. */
    fun onHidden() {
        if (!_state.value.listening) return
        job?.cancel()
        _state.update { it.copy(listening = false, error = "Măsurarea s-a oprit pentru că aplicația a fost închisă.") }
    }

    fun save(value: Int, onSaved: () -> Unit) {
        viewModelScope.launch {
            measurements.save(Metric.PULSE, value, Source.PHONE)
            onSaved()
        }
    }

    private fun onEvent(event: HeartRateEvent) {
        if (event.accuracy == SensorManager.SENSOR_STATUS_NO_CONTACT) {
            contactSince = null
            lastContactAt = 0L
            latestBpm = null
            _state.update { it.copy(noContact = true) }
            return
        }
        val now = clock()
        val value = event.bpm
        val valid = event.accuracy != SensorManager.SENSOR_STATUS_UNRELIABLE && value.isFinite() && value in 30f..220f
        // Senzorul S10 trimite un singur eveniment (0 bpm, nesigur) imediat dupa pornire, chiar fara deget.
        // Consideram ca degetul e pe senzor doar la o valoare valida sau la al doilea eveniment consecutiv.
        val streaming = lastContactAt != 0L && now - lastContactAt < STALE_NANOS
        lastContactAt = now
        if (contactSince == null && (valid || streaming)) contactSince = now
        if (contactSince == null) return
        if (valid) {
            val bpm = value.roundToInt()
            latestBpm = bpm
            latestAt = clock()
            _state.update {
                it.copy(noContact = false, liveSamples = addLiveSample(it.liveSamples, LivePulseSample(event.timestampNanos, bpm)))
            }
        } else {
            latestBpm = null
            _state.update { it.copy(noContact = false) }
        }
    }

    /** @return true cand masurarea s-a terminat. */
    private fun tick(): Boolean {
        val now = clock()
        val bpm = latestBpm?.takeIf { now - latestAt < STALE_NANOS }
        val measurement = session.update(now, bpm?.toFloat())
        val lost = session.signalLost
        // Senzorul nu a mai trimis nimic de contact de ceva vreme: degetul a fost ridicat
        val contact = contactSince != null && now - lastContactAt < STALE_NANOS
        if (!contact || lost) contactSince = null
        val since = contactSince
        val progress = when {
            measurement is MeasurementState.Done -> 1f
            measurement is MeasurementState.Measuring -> pulseProgress(null, measurement.progress)
            // Degetul e pe senzor, dar inca fara valoare: bara avanseaza doar cat exista contact
            since != null -> pulseProgress(now - since, null)
            else -> 0f
        }
        _state.update { it.copy(measurement = measurement, signalLost = lost, progress = progress, noContact = !contact) }
        return measurement is MeasurementState.Done || measurement is MeasurementState.TimedOut
    }

    private companion object {
        const val TICK_MS = 500L
        /** O valoare mai veche de atat inseamna ca degetul a fost ridicat. */
        const val STALE_NANOS = 3_000_000_000L
    }
}
