package com.example.chs.ui.measure

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.ble.ConnectionState
import com.example.chs.ble.VitalSenseRepository
import com.example.chs.data.MeasurementRepository
import com.example.chs.domain.DeviceMeasureState
import com.example.chs.domain.DeviceMeasurement
import com.example.chs.model.Metric
import com.example.chs.model.Source
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Masurarea pulsului sau SpO2 cu dispozitivul VitalSense (ESP32 + MAX30102). */
@OptIn(ExperimentalCoroutinesApi::class)
class DeviceMeasurementViewModel(
    val metric: Metric,
    private val vitalSense: VitalSenseRepository,
    private val measurements: MeasurementRepository,
) : ViewModel() {

    val connected: StateFlow<Boolean> = vitalSense.connectionState
        .map { it is ConnectionState.Connected }
        .stateIn(viewModelScope, SharingStarted.Eagerly, vitalSense.connectionState.value is ConnectionState.Connected)

    private val _state = MutableStateFlow<DeviceMeasureState>(DeviceMeasurement(metric).state)
    val state: StateFlow<DeviceMeasureState> = _state.asStateFlow()

    private var job: Job? = null

    init { start() }

    /** Porneste (sau reporneste) masurarea; la fiecare reconectare o luam de la capat. */
    fun start() {
        job?.cancel()
        job = viewModelScope.launch {
            connected.collectLatest { isConnected ->
                if (!isConnected) return@collectLatest
                val measurement = DeviceMeasurement(metric)
                _state.value = measurement.state
                // Ignoram pachetul deja afisat; asteptam unul nou
                vitalSense.latestVitals.drop(1).filterNotNull().collect { packet ->
                    _state.value = measurement.add(packet)
                }
            }
        }
    }

    fun save(value: Int, onSaved: () -> Unit) {
        viewModelScope.launch {
            measurements.save(metric, value, Source.DEVICE)
            onSaved()
        }
    }
}
