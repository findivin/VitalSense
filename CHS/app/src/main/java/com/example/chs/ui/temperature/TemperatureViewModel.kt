package com.example.chs.ui.temperature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.ble.ConnectionState
import com.example.chs.ble.VitalSenseRepository
import com.example.chs.domain.TemperatureSummary
import com.example.chs.domain.temperatureSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TemperatureUiState(
    val connected: Boolean = false,
    val summary: TemperatureSummary? = null,
    val trend: List<Float> = emptyList(),
)

/** Temperatura pielii (senzor DS18B20 pe dispozitiv). */
class TemperatureViewModel(vitalSense: VitalSenseRepository) : ViewModel() {

    val state: StateFlow<TemperatureUiState> = combine(vitalSense.connectionState, vitalSense.session) { connection, session ->
        TemperatureUiState(
            connected = connection is ConnectionState.Connected || connection is ConnectionState.Reconnecting,
            summary = session.takeIf { it.isNotEmpty() }?.let(::temperatureSummary),
            trend = session.mapNotNull { it.packet.skinTemp },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TemperatureUiState())
}
