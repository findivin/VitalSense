package com.example.chs.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattConnectionSettings
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Un dispozitiv VitalSense gasit la scanare. */
data class FoundDevice(val name: String, val address: String, val rssi: Int)

sealed interface ConnectionState {
    data object Idle : ConnectionState
    data object Scanning : ConnectionState
    data class Connecting(val address: String) : ConnectionState
    data class Connected(val address: String, val info: String?) : ConnectionState
    /** Conexiunea s-a pierdut; reincercam automat. */
    data class Reconnecting(val address: String, val attempt: Int) : ConnectionState
    data class Error(val message: String) : ConnectionState
}

/** Statistici de transmisie, utile pentru a verifica BLE. */
data class LinkStats(val received: Int = 0, val lost: Int = 0)

/**
 * Clientul BLE: scaneaza, se conecteaza la ESP32, se aboneaza la pachetele Live
 * si se reconecteaza automat daca legatura se pierde.
 *
 * Callback-urile BLE vin pe alt thread; MutableStateFlow e sigur de folosit de acolo.
 */
@SuppressLint("MissingPermission") // permisiunile sunt verificate in hasPermissions()
class VitalSenseBleClient(context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)
    private val adapter get() = bluetoothManager?.adapter
    private val handler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val state: StateFlow<ConnectionState> = _state.asStateFlow()

    private val _devices = MutableStateFlow<List<FoundDevice>>(emptyList())
    val devices: StateFlow<List<FoundDevice>> = _devices.asStateFlow()

    private val _latest = MutableStateFlow<VitalsPacket?>(null)
    val latest: StateFlow<VitalsPacket?> = _latest.asStateFlow()

    private val _stats = MutableStateFlow(LinkStats())
    val stats: StateFlow<LinkStats> = _stats.asStateFlow()

    /** Ascultatori pentru fiecare pachet nou (ex: salvare in baza de date, Etapa 7). */
    var onPacket: ((VitalsPacket) -> Unit)? = null

    @Volatile private var gatt: BluetoothGatt? = null
    private var targetAddress: String? = null
    @Volatile private var userDisconnected = false
    private var reconnectAttempt = 0
    private var lastSequence: Int? = null

    // Runnable-uri cu nume, ca sa le putem anula individual
    private val scanTimeout = Runnable {
        if (_state.value == ConnectionState.Scanning) {
            stopScan()
            _state.value = ConnectionState.Idle
        }
    }
    private var pendingReconnect: Runnable? = null

    // ---------------------------------------------------------------
    // Permisiuni si stare Bluetooth
    // ---------------------------------------------------------------

    fun hasPermissions(): Boolean = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
    }

    fun isBluetoothOn(): Boolean = adapter?.isEnabled == true

    // ---------------------------------------------------------------
    // Scanare
    // ---------------------------------------------------------------

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) = handleScanResult(result)

        override fun onBatchScanResults(results: MutableList<ScanResult>) = results.forEach(::handleScanResult)

        override fun onScanFailed(errorCode: Int) {
            _state.value = ConnectionState.Error("Scanarea a eșuat (cod $errorCode).")
        }
    }

    /**
     * Pastram doar dispozitivele VitalSense. Filtram aici, nu cu ScanFilter in hardware:
     * pe unele telefoane filtrul hardware pe UUID de 128 biti nu functioneaza si
     * dispozitivul nu apare deloc (desi nRF Connect, care scaneaza fara filtru, il vede).
     */
    private fun handleScanResult(result: ScanResult) {
        val record = result.scanRecord
        val name = record?.deviceName ?: result.device.name
        val hasService = record?.serviceUuids?.any { it.uuid == VitalSenseProtocol.SERVICE_UUID } == true
        val hasName = name?.startsWith(VitalSenseProtocol.DEVICE_NAME, ignoreCase = true) == true
        if (!hasService && !hasName) return

        val found = FoundDevice(
            name = name ?: VitalSenseProtocol.DEVICE_NAME,
            address = result.device.address,
            rssi = result.rssi,
        )
        _devices.update { list -> (list.filter { it.address != found.address } + found).sortedByDescending { it.rssi } }
    }

    // Android ignora in tacere scanarile daca pornesti mai mult de 5 in 30 s
    private val scanStarts = ArrayDeque<Long>()

    fun startScan() {
        if (!checkReady()) return
        val scanner = adapter?.bluetoothLeScanner ?: return

        val now = SystemClock.elapsedRealtime()
        while (scanStarts.isNotEmpty() && now - scanStarts.first() > SCAN_WINDOW_MS) scanStarts.removeFirst()
        if (scanStarts.size >= MAX_SCANS_PER_WINDOW) {
            val waitS = ((SCAN_WINDOW_MS - (now - scanStarts.first())) / 1000) + 1
            _state.value = ConnectionState.Error("Prea multe căutări la rând. Mai încearcă peste $waitS s.")
            return
        }
        scanStarts.addLast(now)

        stopScan()
        _devices.value = emptyList()
        _state.value = ConnectionState.Scanning

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0)
            .build()

        scanner.startScan(null, settings, scanCallback)

        // Scanarea consuma baterie: o oprim dupa 10 s
        handler.postDelayed(scanTimeout, SCAN_TIMEOUT_MS)
    }

    fun stopScan() {
        handler.removeCallbacks(scanTimeout)
        if (!hasPermissions()) return
        adapter?.bluetoothLeScanner?.stopScan(scanCallback)
    }

    // ---------------------------------------------------------------
    // Conectare / deconectare
    // ---------------------------------------------------------------

    fun connect(address: String) {
        if (!checkReady()) return
        stopScan()
        cancelReconnect()

        targetAddress = address
        userDisconnected = false
        reconnectAttempt = 0
        lastSequence = null
        _stats.value = LinkStats()
        _latest.value = null

        // Starea inainte de openGatt, ca un callback rapid sa nu fie suprascris
        _state.value = ConnectionState.Connecting(address)
        openGatt(address)
    }

    fun disconnect() {
        userDisconnected = true
        targetAddress = null
        stopScan()
        cancelReconnect()
        closeGatt()
        _latest.value = null
        _state.value = ConnectionState.Idle
    }

    private fun openGatt(address: String) {
        val device: BluetoothDevice = adapter?.getRemoteDevice(address) ?: return
        closeGatt()
        gatt = if (Build.VERSION.SDK_INT >= 37) {
            val settings = BluetoothGattConnectionSettings.Builder()
                .setAutoConnectEnabled(false)
                .setTransport(BluetoothDevice.TRANSPORT_LE)
                .build()
            // Executor direct: callback-urile ruleaza pe thread-ul binder, ca la API-ul vechi
            device.connectGatt(settings, { it.run() }, gattCallback)
        } else {
            @Suppress("DEPRECATION")
            device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        }
    }

    private fun closeGatt() {
        if (!hasPermissions()) return
        gatt?.disconnect()
        gatt?.close()
        gatt = null
    }

    private fun scheduleReconnect() {
        val address = targetAddress ?: return
        if (userDisconnected) return

        reconnectAttempt++
        _state.value = ConnectionState.Reconnecting(address, reconnectAttempt)

        // Asteptam din ce in ce mai mult: 2 s, 4 s, 8 s ... maxim 30 s
        val delayMs = (2000L shl (reconnectAttempt - 1).coerceAtMost(4)).coerceAtMost(30_000L)
        cancelReconnect()
        val task = Runnable {
            pendingReconnect = null
            if (!userDisconnected && targetAddress == address) openGatt(address)
        }
        pendingReconnect = task
        handler.postDelayed(task, delayMs)
    }

    private fun cancelReconnect() {
        pendingReconnect?.let(handler::removeCallbacks)
        pendingReconnect = null
    }

    // ---------------------------------------------------------------
    // Evenimente GATT
    // ---------------------------------------------------------------

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.i(TAG, "Conectat la ${g.device.address}, caut serviciile...")
                    reconnectAttempt = 0
                    // Dupa o reconectare ESP32 poate fi repornit: secventa o luam de la capat
                    lastSequence = null
                    g.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.i(TAG, "Deconectat (status $status)")
                    // Pe thread-ul principal, ca sa nu ne certam cu connect()/disconnect()
                    handler.post {
                        g.close()
                        // Un callback intarziat de la o conexiune veche nu trebuie
                        // sa strice conexiunea curenta
                        if (gatt !== g) return@post
                        gatt = null
                        scheduleReconnect()
                    }
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val service = g.getService(VitalSenseProtocol.SERVICE_UUID)
            if (status != BluetoothGatt.GATT_SUCCESS || service == null) {
                failConnection(g, "Dispozitivul nu are serviciul VitalSense.")
                return
            }

            // Mai intai citim Info (versiunea firmware), apoi activam NOTIFY
            val info = service.getCharacteristic(VitalSenseProtocol.INFO_UUID)
            if (info != null) g.readCharacteristic(info) else enableNotifications(g)
        }

        // Android 13+ (API 33)
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            handleInfo(g, c, value, status)
        }

        // Android 12 (API 31-32)
        @Deprecated("Folosit doar pe Android < 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) handleInfo(g, c, c.value ?: ByteArray(0), status)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            if (d.uuid != VitalSenseProtocol.CCCD_UUID) return
            if (status == BluetoothGatt.GATT_SUCCESS) {
                val current = _state.value
                val info = (current as? ConnectionState.Connected)?.info
                _state.value = ConnectionState.Connected(g.device.address, info)
                Log.i(TAG, "Notificari activate")
            } else {
                failConnection(g, "Nu am putut activa notificările (cod $status).")
            }
        }

        // Android 13+
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            handlePacket(c, value)
        }

        // Android 12. Pe 13+ e apelata doar daca varianta noua nu e suprascrisa; filtram ca masura de siguranta.
        @Deprecated("Folosit doar pe Android < 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) handlePacket(c, c.value ?: return)
        }
    }

    private fun handleInfo(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
        if (c.uuid == VitalSenseProtocol.INFO_UUID) {
            val info = if (status == BluetoothGatt.GATT_SUCCESS) value.toString(Charsets.UTF_8) else null
            _state.value = ConnectionState.Connected(g.device.address, info)
            enableNotifications(g)
        }
    }

    private fun enableNotifications(g: BluetoothGatt) {
        val live = g.getService(VitalSenseProtocol.SERVICE_UUID)
            ?.getCharacteristic(VitalSenseProtocol.LIVE_UUID)
            ?: return failConnection(g, "Dispozitivul nu are caracteristica Live.")

        // 1. Local: Android trimite notificarile catre callback-ul nostru
        g.setCharacteristicNotification(live, true)

        // 2. La distanta: scriem 0x0001 in descriptorul CCCD al ESP32
        val cccd = live.getDescriptor(VitalSenseProtocol.CCCD_UUID)
            ?: return failConnection(g, "Caracteristica Live nu suportă notificări.")
        val enable = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeDescriptor(cccd, enable)
        } else {
            @Suppress("DEPRECATION")
            cccd.value = enable
            @Suppress("DEPRECATION")
            g.writeDescriptor(cccd)
        }
    }

    private fun handlePacket(c: BluetoothGattCharacteristic, value: ByteArray) {
        if (c.uuid != VitalSenseProtocol.LIVE_UUID) return

        val packet = VitalsPacket.parse(value)
        if (packet == null) {
            Log.w(TAG, "Pachet invalid (${value.size} bytes)")
            return
        }

        // Numarul de secventa ne arata pachetele pierdute
        val previous = lastSequence
        val lost = if (previous == null) 0 else ((packet.sequence - previous - 1) and 0xFFFF).coerceAtMost(1000)
        lastSequence = packet.sequence

        _stats.update { it.copy(received = it.received + 1, lost = it.lost + lost) }
        _latest.value = packet
        onPacket?.invoke(packet)
    }

    /** Eroare permanenta: oprim conexiunea fara sa mai reincercam. */
    private fun failConnection(g: BluetoothGatt, message: String) {
        userDisconnected = true
        _state.value = ConnectionState.Error(message)
        g.disconnect()
    }

    private fun checkReady(): Boolean {
        if (!hasPermissions()) {
            _state.value = ConnectionState.Error("Lipsesc permisiunile Bluetooth.")
            return false
        }
        if (!isBluetoothOn()) {
            _state.value = ConnectionState.Error("Bluetooth este oprit. Pornește-l din setări.")
            return false
        }
        return true
    }

    companion object {
        private const val TAG = "VitalSenseBle"
        private const val SCAN_TIMEOUT_MS = 10_000L
        private const val SCAN_WINDOW_MS = 30_000L
        private const val MAX_SCANS_PER_WINDOW = 5

        val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    }
}
