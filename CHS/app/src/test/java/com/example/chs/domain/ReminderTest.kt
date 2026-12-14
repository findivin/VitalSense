package com.example.chs.domain

import com.example.chs.model.Metric
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class ReminderTest {
    private val now = ZonedDateTime.parse("2026-12-14T08:00:00+02:00[Europe/Chisinau]")
    private val morning = Reminder(Metric.PULSE, 480)
    private val evening = Reminder(Metric.PULSE, 1200)
    private val oxygen = Reminder(Metric.OXYGEN, 480)

    @Test fun noActiveTimes() {
        assertNull(emptyList<Reminder>().nextReminder(Metric.PULSE, now))
        assertNull(listOf(oxygen, morning.copy(enabled = false)).nextReminder(Metric.PULSE, now))
    }

    @Test fun sameMinuteDoesNotRepeat() {
        assertEquals(now.plusDays(1), morning.nextAfter(now))
        assertEquals(now, morning.nextAfter(now.minusSeconds(1)))
        assertEquals(now.plusDays(1), morning.nextAfter(now.plusSeconds(30)))
    }

    @Test fun schedulesAreIndependentAndOrdered() {
        val list = listOf(evening, oxygen, morning)
        assertEquals(evening to now.plusHours(12), list.nextReminder(Metric.PULSE, now))
        assertEquals(oxygen to now.plusDays(1), list.nextReminder(Metric.OXYGEN, now))
        assertEquals(morning to now.plusDays(1), list.nextReminder(Metric.PULSE, now.plusHours(13)))
    }

    @Test fun midnightAndYearChange() {
        val time = ZonedDateTime.parse("2026-12-31T23:59:59Z")
        assertEquals(time.plusSeconds(1), Reminder(Metric.OXYGEN, 0).nextAfter(time))
    }

    @Test fun daylightSavingPreservesLocalTime() {
        val spring = ZonedDateTime.parse("2026-03-28T08:00:00+01:00[Europe/Berlin]")
        val autumn = ZonedDateTime.parse("2026-10-24T08:00:00+02:00[Europe/Berlin]")
        assertEquals(spring.plusHours(23), morning.nextAfter(spring))
        assertEquals(autumn.plusHours(25), morning.nextAfter(autumn))
    }

    @Test fun repeatedLocalHourOnlyRingsOnce() {
        val first = ZonedDateTime.parse("2026-10-25T02:30:00+02:00[Europe/Berlin]")
        assertEquals(first.plusDays(1), Reminder(Metric.PULSE, 150).nextAfter(first))
    }
}
