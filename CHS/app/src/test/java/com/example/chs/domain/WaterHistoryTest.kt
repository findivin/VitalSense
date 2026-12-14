package com.example.chs.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class WaterHistoryTest {
    private val today = LocalDate.of(2026, 12, 14)

    @Test fun rollingWeekMatchesLoggedDaysOnly() {
        val history = waterHistory(mapOf(today to 500, today.minusDays(6) to 750, today.minusDays(7) to 900), today)
        assertEquals(625, history.average)
        assertEquals(2, history.daysLogged)
        assertEquals(listOf(750, null, null, null, null, null, 500), history.buckets.map { it.average })
    }

    @Test fun weeksStartOnMondayAndUseWeightedDailyMean() {
        val history = waterHistory(mapOf(today to 500, today.minusDays(1) to 750, today.minusDays(2) to 1250), today, Period.WEEKS)
        assertEquals(8, history.buckets.size)
        assertEquals(today.minusWeeks(7), history.buckets.first().start)
        assertEquals(today.plusDays(6), history.buckets.last().end)
        assertEquals(1000, history.buckets[6].average)
        assertEquals(833, history.average)
    }

    @Test fun leapDayAndPreviousYearAreIncluded() {
        val leap = LocalDate.of(2024, 2, 29)
        val history = waterHistory(mapOf(leap to 300), today, Period.MONTHS, 2)
        assertEquals(12, history.buckets.size)
        assertEquals(leap, history.buckets[1].end)
        assertEquals(300, history.average)
        assertEquals(LocalDate.of(2024, 12, 31), history.buckets.last().end)
    }

    @Test fun emptyAndAdjacentPeriodsDoNotOverlap() {
        for (period in Period.entries) {
            val current = waterHistory(emptyMap(), today, period)
            val previous = waterHistory(emptyMap(), today, period, 1)
            assertNull(previous.average)
            assertEquals(current.buckets.first().start, previous.buckets.last().end.plusDays(1))
        }
    }
}
