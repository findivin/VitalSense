package com.example.chs.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalsPacketTest {

    private fun hex(s: String): ByteArray =
        s.split("-").map { it.toInt(16).toByte() }.toByteArray()

    // Acelasi pachet ca exemplul din firmware tools/decode_packet.py
    private val sample = hex("01-F7-04-00-AE-02-D6-03-8F-0C-23-00-0E-00-05-00-3C-00-00-00")

    @Test
    fun decodesSamplePacket() {
        val p = VitalsPacket.parse(sample)!!

        assertTrue(p.pulseSensorOk)
        assertTrue(p.fingerPresent)
        assertEquals(68.6f, p.bpm!!, 0.01f)
        assertNull("SPO2_VALID nu e setat", p.spo2)
        assertEquals(32.15f, p.skinTemp!!, 0.001f)
        assertTrue(p.tempStable)
        assertTrue(p.motionSensorOk)
        assertTrue(p.motionCalibrated)
        assertFalse(p.signalUnstable)
        assertEquals(0.35f, p.perfusionIndex, 0.001f)
        assertEquals(ActivityLevel.REST, p.activity)
        assertEquals(0.014f, p.activityRms, 0.0001f)
        assertEquals(5, p.sequence)
        assertEquals(60L, p.uptimeSeconds)
    }

    @Test
    fun negativeTemperatureKeepsSign() {
        val bytes = sample.copyOf()
        // temp_x100 = -250 (0xFF06) => -2.50 C
        bytes[8] = 0x06
        bytes[9] = 0xFF.toByte()
        assertEquals(-2.5f, VitalsPacket.parse(bytes)!!.skinTemp!!, 0.001f)
    }

    @Test
    fun rejectsWrongSizeOrVersion() {
        assertNull(VitalsPacket.parse(ByteArray(19)))
        val wrongVersion = sample.copyOf().also { it[0] = 2 }
        assertNull(VitalsPacket.parse(wrongVersion))
    }
}
