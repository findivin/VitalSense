package com.example.chs.domain

import com.example.chs.ble.ActivityLevel
import com.example.chs.ble.VitalsPacket
import com.example.chs.model.Metric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMeasurementTest {

    private fun packet(
        bpm: Float? = 72f,
        spo2: Float? = 97f,
        finger: Boolean = true,
        unstable: Boolean = false,
        seq: Int = 0,
    ) = VitalsPacket(
        pulseSensorOk = true, fingerPresent = finger, bpm = bpm, spo2 = spo2,
        signalUnstable = unstable, saturated = false, perfusionIndex = 1f,
        tempSensorOk = true, skinTemp = 33f, tempStable = true,
        motionSensorOk = true, motionCalibrated = true, activity = ActivityLevel.REST, activityRms = 0f,
        sequence = seq, uptimeSeconds = seq.toLong(),
    )

    @Test
    fun pulseResultIsMedianOfValidValues() {
        val m = DeviceMeasurement(Metric.PULSE, needed = 5)
        listOf(70f, 72f, 200f, 71f, 73f).forEach { m.add(packet(bpm = it)) }
        assertEquals(DeviceMeasureState.Done(72), m.state)
    }

    @Test
    fun ignoresPacketsWithoutFingerOrUnstable() {
        val m = DeviceMeasurement(Metric.PULSE, needed = 3)
        m.add(packet(finger = false))
        m.add(packet(unstable = true))
        val s = m.add(packet(bpm = 80f))
        assertTrue(s is DeviceMeasureState.Measuring)
        assertEquals(1 / 3f, (s as DeviceMeasureState.Measuring).progress, 0.001f)
    }

    @Test
    fun oxygenUsesSpo2AndSkipsMissingValues() {
        val m = DeviceMeasurement(Metric.OXYGEN, needed = 2)
        m.add(packet(spo2 = null))
        m.add(packet(spo2 = 96f))
        m.add(packet(spo2 = 98f))
        assertEquals(DeviceMeasureState.Done(97), m.state)
    }

    @Test
    fun timesOutWithoutEnoughValidValues() {
        val m = DeviceMeasurement(Metric.PULSE, needed = 5, maxPackets = 4)
        repeat(4) { m.add(packet(finger = false)) }
        assertEquals(DeviceMeasureState.TimedOut, m.state)
    }
}
