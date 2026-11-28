package com.example.chs.ui.measure

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.data.MeasurementRepository
import com.example.chs.domain.MeasurementSession
import com.example.chs.domain.MeasurementState
import com.example.chs.domain.PpgBuffer
import com.example.chs.domain.SensorInfo
import com.example.chs.domain.Spo2Calculator
import com.example.chs.domain.describeSignal
import com.example.chs.domain.waveform
import com.example.chs.model.Metric
import com.example.chs.model.Source
import com.example.chs.sensors.PhoneSensors
import com.example.chs.sensors.PpgEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PhoneOxygenUiState(
    val measurement: MeasurementState = MeasurementState.WaitingForFinger,
    val listening: Boolean = false,
    val signalLost: Boolean = false,
    val error: String? = null,
    val canRetry: Boolean = true,
    val wave: List<Float> = emptyList(),
    val diagnostics: String = "",
)

/** Masurarea SpO2 cu senzorul de lumina rosie/infrarosie al telefonului. */
class PhoneOxygenViewModel(
    private val sensors: PhoneSensors,
    private val measurements: MeasurementRepository,
    private val clock: () -> Long = SystemClock::elapsedRealtimeNanos,
) : ViewModel() {

    private val _state = MutableStateFlow(PhoneOxygenUiState())
    val state: StateFlow<PhoneOxygenUiState> = _state.asStateFlow()

    val allSensors: List<SensorInfo> get() = sensors.allSensors
    val usedSensors: String get() = sensors.ppgDescription

    private val buffer = PpgBuffer()
    private val session = MeasurementSession()
    private var job: Job? = null

    init { start() }

    fun start() {
        job?.cancel()
        buffer.clear()
        session.reset()
        _state.value = PhoneOxygenUiState()

        if (!sensors.hasPpg) {
            _state.update {
                it.copy(error = "Senzorul de lumină roșie/infraroșie nu este accesibil aplicațiilor pe acest dispozitiv.", canRetry = false)
            }
            return
        }

        job = viewModelScope.launch {
            _state.update { it.copy(listening = true) }
            val collector = launch {
                sensors.ppg()
                    .catch { e -> _state.update { it.copy(error = e.message) } }
                    .collect { event ->
                        when (event) {
                            is PpgEvent.Ir -> buffer.addIr(event.sample)
                            is PpgEvent.Red -> buffer.addRed(event.sample)
                            is PpgEvent.Both -> buffer.addBoth(event.timestampNanos, event.ir, event.red)
                        }
                    }
            }
            while (isActive && collector.isActive) {
                delay(TICK_MS)
                if (tick()) break
            }
            collector.cancel()
            _state.update { it.copy(listening = false) }
        }
    }

    fun onHidden() {
        if (!_state.value.listening) return
        job?.cancel()
        _state.update { it.copy(listening = false, error = "Măsurarea s-a oprit. Reveniți și încercați din nou.") }
    }

    fun save(value: Int, onSaved: () -> Unit) {
        viewModelScope.launch {
            measurements.save(Metric.OXYGEN, value, Source.PHONE)
            onSaved()
        }
    }

    private fun tick(): Boolean {
        val samples = buffer.paired()
        val estimate = Spo2Calculator.estimate(samples)
        val measurement = session.update(clock(), estimate?.spo2)
        _state.update {
            it.copy(
                measurement = measurement,
                signalLost = session.signalLost,
                wave = waveform(samples),
                diagnostics = describeSignal(samples, estimate),
            )
        }
        return measurement is MeasurementState.Done || measurement is MeasurementState.TimedOut
    }

    private companion object {
        const val TICK_MS = 500L
    }
}
