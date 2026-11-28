package com.example.chs.ui.device

import androidx.lifecycle.ViewModel
import com.example.chs.ble.FoundDevice
import com.example.chs.ble.VitalSenseRepository

/**
 * ViewModel pentru ecranul Dispozitiv (MVVM).
 * Ecranul doar afiseaza starea si trimite actiunile utilizatorului aici;
 * nu stie nimic despre Bluetooth.
 */
class DeviceViewModel(private val repository: VitalSenseRepository) : ViewModel() {

    val connectionState = repository.connectionState
    val foundDevices = repository.foundDevices
    val latestVitals = repository.latestVitals
    val linkStats = repository.linkStats

    fun hasPermissions() = repository.hasPermissions()

    fun scan() = repository.startScan()
    fun connect(device: FoundDevice) = repository.connect(device.address)
    fun disconnect() = repository.disconnect()

    override fun onCleared() {
        // Oprim doar scanarea; conexiunea ramane activa pentru restul aplicatiei
        repository.stopScan()
    }
}
