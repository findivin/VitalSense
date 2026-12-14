package com.example.chs.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class WaterBucket(val start: LocalDate, val end: LocalDate, val average: Int?)
data class WaterHistory(val buckets: List<WaterBucket>, val average: Int?, val daysLogged: Int)

// Media este cea a totalurilor zilnice înregistrate. Nu ponderăm egal săptămânile incomplete.
fun waterHistory(
    totals: Map<LocalDate, Int>,
    date: LocalDate,
    period: Period = Period.DAYS,
    page: Int = 0,
): WaterHistory {
    val offset = page.toLong() * period.count
    val first = when (period) {
        Period.DAYS -> date.minusDays(6 + offset)
        Period.WEEKS -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(7 + offset)
        Period.MONTHS -> date.withDayOfYear(1).minusMonths(offset)
    }
    fun boundary(i: Int) = when (period) {
        Period.DAYS -> first.plusDays(i.toLong())
        Period.WEEKS -> first.plusWeeks(i.toLong())
        Period.MONTHS -> first.plusMonths(i.toLong())
    }
    var total = 0L
    var count = 0
    val buckets = List(period.count) { i ->
        val start = boundary(i)
        val end = boundary(i + 1).minusDays(1)
        val days = (start.toEpochDay()..end.toEpochDay()).mapNotNull { totals[LocalDate.ofEpochDay(it)] }
        val sum = days.sumOf { it.toLong() }
        total += sum
        count += days.size
        WaterBucket(start, end, if (days.isEmpty()) null else (sum.toDouble() / days.size).roundToInt())
    }
    return WaterHistory(buckets, if (count == 0) null else (total.toDouble() / count).roundToInt(), count)
}
