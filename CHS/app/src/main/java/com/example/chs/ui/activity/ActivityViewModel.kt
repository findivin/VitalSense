package com.example.chs.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.ble.ConnectionState
import com.example.chs.ble.VitalSenseRepository
import com.example.chs.domain.ActivitySummary
import com.example.chs.domain.activitySummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ActivityUiState(
    val connected: Boolean = false,
    val summary: ActivitySummary? = null,
    /** Intensitatea miscarii (RMS, in g) in sesiune, pentru grafic. */
    val trend: List<Float> = emptyList(),
)

/** Activitatea fizica (accelerometrul MPU6500 de pe dispozitiv). */
class ActivityViewModel(vitalSense: VitalSenseRepository) : ViewModel() {

    val state: StateFlow<ActivityUiState> = combine(vitalSense.connectionState, vitalSense.session) { connection, session ->
        ActivityUiState(
            connected = connection is ConnectionState.Connected || connection is ConnectionState.Reconnecting,
            summary = session.takeIf { it.isNotEmpty() }?.let(::activitySummary),
            trend = session.filter { it.packet.motionSensorOk }.map { it.packet.activityRms },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActivityUiState())
}
