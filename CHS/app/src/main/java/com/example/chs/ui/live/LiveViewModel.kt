package com.example.chs.ui.live

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.ble.ConnectionState
import com.example.chs.ble.LinkStats
import com.example.chs.ble.VitalSenseRepository
import com.example.chs.ble.VitalsPacket
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LiveUiState(
    val connection: ConnectionState = ConnectionState.Idle,
    val vitals: VitalsPacket? = null,
    /** Pulsul din sesiune (doar valorile valide), pentru grafic. */
    val pulseTrend: List<Float> = emptyList(),
    val stats: LinkStats = LinkStats(),
) {
    val connected: Boolean get() = connection is ConnectionState.Connected || connection is ConnectionState.Reconnecting
}

/** Monitorizare live: toate valorile dispozitivului intr-un singur ecran. */
class LiveViewModel(vitalSense: VitalSenseRepository) : ViewModel() {

    val state: StateFlow<LiveUiState> = combine(
        vitalSense.connectionState,
        vitalSense.latestVitals,
        vitalSense.session,
        vitalSense.linkStats,
    ) { connection, vitals, session, stats ->
        LiveUiState(connection, vitals, session.mapNotNull { it.packet.bpm }, stats)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveUiState())
}
