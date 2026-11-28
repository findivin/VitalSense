package com.example.chs.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.ble.ConnectionState
import com.example.chs.ble.VitalSenseRepository
import com.example.chs.ble.VitalsPacket
import com.example.chs.data.MeasurementRepository
import com.example.chs.data.ProfileRepository
import com.example.chs.model.Metric
import com.example.chs.model.Profile
import com.example.chs.model.Reading
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val profiles: List<Profile> = emptyList(),
    /** null cat timp se incarca datele. */
    val selected: Profile? = null,
    val latestPulse: Reading? = null,
    val latestOxygen: Reading? = null,
    val device: ConnectionState = ConnectionState.Idle,
    val vitals: VitalsPacket? = null,
)

class HomeViewModel(
    private val profiles: ProfileRepository,
    measurements: MeasurementRepository,
    vitalSense: VitalSenseRepository,
) : ViewModel() {

    val state: StateFlow<HomeUiState> = combine(
        profiles.profiles,
        profiles.selectedProfile,
        combine(measurements.observeLatest(Metric.PULSE), measurements.observeLatest(Metric.OXYGEN), ::Pair),
        vitalSense.connectionState,
        vitalSense.latestVitals,
    ) { list, selected, (pulse, oxygen), device, vitals ->
        HomeUiState(list, selected, pulse, oxygen, device, vitals)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun selectProfile(profile: Profile) {
        viewModelScope.launch { profiles.select(profile) }
    }

    fun addProfile(name: String, age: Int?, description: String) {
        viewModelScope.launch { profiles.add(name, age, description) }
    }
}
