package com.example.chs.data

import com.example.chs.data.local.MeasurementDao
import com.example.chs.data.local.MeasurementEntity
import com.example.chs.data.local.toReading
import com.example.chs.model.Metric
import com.example.chs.model.Reading
import com.example.chs.model.Source
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.time.Instant

/** Masuratorile profilului selectat, indiferent de sursa (telefon sau dispozitiv). */
@OptIn(ExperimentalCoroutinesApi::class)
class MeasurementRepository(
    private val dao: MeasurementDao,
    private val profiles: ProfileRepository,
) {
    /** Toate masuratorile, cele mai noi primele. Se schimba automat cand schimbi profilul. */
    fun observe(metric: Metric): Flow<List<Reading>> =
        profiles.selectedProfile.flatMapLatest { profile ->
            dao.observe(profile.id, metric).map { list -> list.map { it.toReading() } }
        }

    fun observeLatest(metric: Metric): Flow<Reading?> =
        profiles.selectedProfile.flatMapLatest { profile ->
            dao.observeLatest(profile.id, metric).map { it?.toReading() }
        }

    suspend fun save(metric: Metric, value: Int, source: Source, time: Instant = Instant.now()) {
        val profile = profiles.selectedProfile.first()
        dao.insert(MeasurementEntity(profileId = profile.id, metric = metric, value = value, time = time, source = source))
    }
}
