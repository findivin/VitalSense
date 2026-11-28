package com.example.chs.ble

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * Formatul pachetului "Live" trimis de ESP32.
 * OGLINDA EXACTA a fisierului firmware src/ble_protocol.h (protocol 1).
 * Daca modifici formatul acolo, il modifici si aici.
 */
object VitalSenseProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("77640001-6f68-4405-8f91-f3ae0157a34c")
    val LIVE_UUID: UUID = UUID.fromString("77640002-6f68-4405-8f91-f3ae0157a34c")
    val INFO_UUID: UUID = UUID.fromString("77640003-6f68-4405-8f91-f3ae0157a34c")

    // Descriptorul standard prin care activam NOTIFY (Client Characteristic Configuration)
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    /** Numele din firmware config.h (BLE_DEVICE_NAME). */
    const val DEVICE_NAME = "VitalSense"

    const val VERSION = 1
    const val PACKET_SIZE = 20
}

enum class ActivityLevel(val label: String) {
    REST("Repaus"), LIGHT("Ușor"), ACTIVE("Activ");

    companion object {
        fun fromCode(code: Int): ActivityLevel = entries.getOrElse(code) { REST }
    }
}

/** Un pachet decodat. Valorile null = invalide (flag-ul lor nu era setat). */
data class VitalsPacket(
    val pulseSensorOk: Boolean,
    val fingerPresent: Boolean,
    val bpm: Float?,
    val spo2: Float?,
    val signalUnstable: Boolean,
    val saturated: Boolean,
    val perfusionIndex: Float,

    val tempSensorOk: Boolean,
    val skinTemp: Float?,
    val tempStable: Boolean,

    val motionSensorOk: Boolean,
    val motionCalibrated: Boolean,
    val activity: ActivityLevel,
    val activityRms: Float,

    val sequence: Int,
    val uptimeSeconds: Long,
) {
    companion object {
        /** Decodeaza 20 de bytes little-endian. Intoarce null daca pachetul nu e valid. */
        fun parse(bytes: ByteArray): VitalsPacket? {
            if (bytes.size != VitalSenseProtocol.PACKET_SIZE) return null

            val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

            val version = b.get().toInt() and 0xFF
            if (version != VitalSenseProtocol.VERSION) return null

            val flags = b.get().toInt() and 0xFF
            val flags2 = b.get().toInt() and 0xFF
            val activity = b.get().toInt() and 0xFF
            val bpmX10 = b.short.toInt() and 0xFFFF
            val spo2X10 = b.short.toInt() and 0xFFFF
            val tempX100 = b.short.toInt()            // cu semn
            val piX100 = b.short.toInt() and 0xFFFF
            val rmsX1000 = b.short.toInt() and 0xFFFF
            val sequence = b.short.toInt() and 0xFFFF
            val uptime = b.int.toLong() and 0xFFFFFFFFL

            fun has(bit: Int) = flags and (1 shl bit) != 0
            fun has2(bit: Int) = flags2 and (1 shl bit) != 0

            return VitalsPacket(
                pulseSensorOk = has(0),
                fingerPresent = has(1),
                bpm = if (has(2)) bpmX10 / 10f else null,
                spo2 = if (has(3)) spo2X10 / 10f else null,
                signalUnstable = has2(0),
                saturated = has2(1),
                perfusionIndex = piX100 / 100f,

                tempSensorOk = has(4),
                skinTemp = if (has(5)) tempX100 / 100f else null,
                tempStable = has(6),

                motionSensorOk = has(7),
                motionCalibrated = has2(2),
                activity = ActivityLevel.fromCode(activity),
                activityRms = rmsX1000 / 1000f,

                sequence = sequence,
                uptimeSeconds = uptime,
            )
        }
    }
}
