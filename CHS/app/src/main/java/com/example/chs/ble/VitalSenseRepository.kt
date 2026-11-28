package com.example.chs.ble

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Un pachet primit de la dispozitiv, cu momentul primirii. */
data class VitalsSample(val timeMillis: Long, val packet: VitalsPacket)

/**
 * Sursa unica de date de la dispozitivul VitalSense (Repository Pattern).
 *
 * Exista o singura instanta pentru toata aplicatia, ca legatura BLE sa nu se
 * piarda cand utilizatorul schimba ecranul. ViewModel-urile citesc de aici;
 * la Etapa 7 tot aici vom salva pachetele in baza de date.
 */
class VitalSenseRepository private constructor(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    private val client = VitalSenseBleClient(context)

    val connectionState = client.state
    val foundDevices = client.devices
    val latestVitals = client.latest
    val linkStats = client.stats

    /**
     * Pachetele din sesiunea curenta (ultimele [SESSION_SIZE], adica ~10 minute la 1 pachet/s),
     * pentru graficele live de temperatura, activitate si puls. Se pastreaza doar in memorie.
     */
    private val _session = MutableStateFlow<List<VitalsSample>>(emptyList())
    val session: StateFlow<List<VitalsSample>> = _session.asStateFlow()

    init {
        // Vine pe thread-ul Bluetooth; MutableStateFlow.update e sigur de folosit de acolo
        client.onPacket = { packet ->
            _session.update { (it + VitalsSample(clock(), packet)).takeLast(SESSION_SIZE) }
        }
    }

    fun hasPermissions() = client.hasPermissions()
    fun isBluetoothOn() = client.isBluetoothOn()

    fun startScan() = client.startScan()
    fun stopScan() = client.stopScan()

    fun connect(address: String) {
        _session.value = emptyList()
        client.connect(address)
    }

    fun disconnect() = client.disconnect()

    companion object {
        const val SESSION_SIZE = 600

        @Volatile
        private var instance: VitalSenseRepository? = null

        fun get(context: Context): VitalSenseRepository =
            instance ?: synchronized(this) {
                instance ?: VitalSenseRepository(context.applicationContext).also { instance = it }
            }
    }
}
