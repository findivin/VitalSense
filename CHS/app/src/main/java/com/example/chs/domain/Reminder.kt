package com.example.chs.domain

import com.example.chs.model.Metric
import java.time.LocalTime
import java.time.ZonedDateTime

data class Reminder(val metric: Metric, val minute: Int, val enabled: Boolean = true) {
    init { require(minute in 0 until 1440) }

    val time: LocalTime get() = LocalTime.of(minute / 60, minute % 60)

    // Ora locală se păstrează la trecerea la ora de vară/iarnă. Într-o oră
    // repetată alegem prima apariție, astfel încât mementoul să nu sune de două ori.
    fun nextAfter(now: ZonedDateTime): ZonedDateTime {
        fun atDay(offset: Long) = now.toLocalDate().plusDays(offset).atTime(time).atZone(now.zone)
        return atDay(0).takeIf { it.isAfter(now) } ?: atDay(1)
    }
}

fun List<Reminder>.nextReminder(metric: Metric, now: ZonedDateTime): Pair<Reminder, ZonedDateTime>? =
    asSequence().filter { it.metric == metric && it.enabled }
        .map { it to it.nextAfter(now) }.minByOrNull { it.second.toInstant() }
