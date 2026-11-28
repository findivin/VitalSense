package com.example.chs.domain

import com.example.chs.ble.ActivityLevel
import com.example.chs.ble.VitalsPacket
import com.example.chs.ble.VitalsSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionStatsTest {

    private fun sample(
        seconds: Int,
        temp: Float? = 33f,
        activity: ActivityLevel = ActivityLevel.REST,
        motionOk: Boolean = true,
        stable: Boolean = true,
    ) = VitalsSample(
        timeMillis = seconds * 1000L,
        packet = VitalsPacket(
            pulseSensorOk = true, fingerPresent = false, bpm = null, spo2 = null,
            signalUnstable = false, saturated = false, perfusionIndex = 0f,
            tempSensorOk = true, skinTemp = temp, tempStable = stable,
            motionSensorOk = motionOk, motionCalibrated = true, activity = activity, activityRms = 0.01f,
            sequence = seconds, uptimeSeconds = seconds.toLong(),
        ),
    )

    @Test
    fun temperatureStatsAndTrend() {
        // 32 °C urca la 33 °C in 2 minute => +0,5 °C/min
        val samples = (0..120).map { sample(it, temp = 32f + it / 120f) }
        val t = temperatureSummary(samples)
        assertEquals(33f, t.current!!, 0.001f)
        assertEquals(32f, t.min!!, 0.001f)
        assertEquals(33f, t.max!!, 0.001f)
        assertEquals(32.5f, t.average!!, 0.01f)
        assertEquals(0.5f, t.trendPerMinute!!, 0.01f)
        assertTrue(t.stable)
    }

    @Test
    fun temperatureTrendNeedsAtLeastOneMinute() {
        val t = temperatureSummary((0..30).map { sample(it) })
        assertNull(t.trendPerMinute)
    }

    @Test
    fun temperatureIgnoresMissingValues() {
        val t = temperatureSummary(listOf(sample(0, temp = null), sample(1, temp = 34f), sample(2, temp = null)))
        assertNull(t.current)
        assertEquals(34f, t.max!!, 0.001f)
    }

    @Test
    fun skinLabels() {
        assertTrue(skinTemperatureLabel(28f).startsWith("Piele rece"))
        assertTrue(skinTemperatureLabel(33f).startsWith("În intervalul"))
        assertTrue(skinTemperatureLabel(37f).startsWith("Piele caldă"))
    }

    @Test
    fun activityTimeByLevelCapsGaps() {
        val samples = listOf(
            sample(0, activity = ActivityLevel.REST),
            sample(10, activity = ActivityLevel.LIGHT),   // pauza de 10 s => numaram doar 5 s de repaus
            sample(12, activity = ActivityLevel.ACTIVE),
            sample(15, activity = ActivityLevel.ACTIVE),
        )
        val a = activitySummary(samples)
        assertEquals(5, a.secondsByLevel[ActivityLevel.REST])
        assertEquals(2, a.secondsByLevel[ActivityLevel.LIGHT])
        assertEquals(3, a.secondsByLevel[ActivityLevel.ACTIVE])
        assertEquals(0.5f, a.movingShare, 0.001f)
        assertEquals(ActivityLevel.ACTIVE, a.current)
    }

    @Test
    fun activityWithoutSensor() {
        val a = activitySummary(listOf(sample(0, motionOk = false), sample(1, motionOk = false)))
        assertFalse(a.sensorOk)
        assertNull(a.current)
        assertEquals(0, a.totalSeconds)
    }
}
