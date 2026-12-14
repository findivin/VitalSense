package com.example.chs.data

import com.example.chs.data.local.WaterDao
import com.example.chs.data.local.WaterEntry
import com.example.chs.data.local.WaterSettings
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*

data class WaterLog(
    val settings: WaterSettings,
    val today: LocalDate,
    val totals: Map<LocalDate, Int>,
) {
    val todayMl get() = totals[today] ?: 0
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class WaterRepository(private val dao: WaterDao, profiles: ProfileRepository) {
    private val today = flow {
        while (true) {
            val now = LocalDateTime.now()
            emit(now.toLocalDate())
            delay(60_000L - now.second * 1000L - now.nano / 1_000_000L)
        }
    }.distinctUntilChanged()

    val log = profiles.selectedProfile.flatMapLatest { profile ->
        combine(dao.settings(profile.id), dao.totals(profile.id), today) { settings, totals, day ->
            WaterLog(
                settings ?: WaterSettings(profile.id),
                day,
                totals.associate { LocalDate.ofEpochDay(it.day) to it.total },
            )
        }
    }

    fun entries(profileId: Long, day: LocalDate) = dao.entries(profileId, day.toEpochDay())

    suspend fun add(settings: WaterSettings, day: LocalDate) {
        val now = LocalDateTime.now()
        if (day > now.toLocalDate()) return
        dao.add(WaterEntry(profileId = settings.profileId, day = day.toEpochDay(),
            minute = now.hour * 60 + now.minute, ml = settings.cup))
    }

    suspend fun remove(entry: WaterEntry) = dao.remove(entry)

    suspend fun save(settings: WaterSettings) {
        require(settings.cup in 1..5000 && settings.goal in 1..20000)
        dao.save(settings)
    }
}
