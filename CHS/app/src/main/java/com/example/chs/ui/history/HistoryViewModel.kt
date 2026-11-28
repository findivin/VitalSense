package com.example.chs.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.data.MeasurementRepository
import com.example.chs.data.ProfileRepository
import com.example.chs.domain.Period
import com.example.chs.domain.PulseBucket
import com.example.chs.domain.bucketsFor
import com.example.chs.model.Metric
import com.example.chs.model.Profile
import com.example.chs.model.Reading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class HistoryUiState(
    val metric: Metric,
    val profiles: List<Profile> = emptyList(),
    val selected: Profile? = null,
    val readings: List<Reading> = emptyList(),
    val period: Period = Period.DAYS,
    /** 0 = perioada curenta, -1 = cea dinainte etc. */
    val offset: Int = 0,
    val buckets: List<PulseBucket> = emptyList(),
    val countInPeriod: Int = 0,
    /** Media pe perioada afisata, sau null daca nu exista masuratori. */
    val average: Int? = null,
) {
    val start: LocalDate? get() = buckets.firstOrNull()?.start
    val end: LocalDate? get() = buckets.lastOrNull()?.end
    val canGoNext: Boolean get() = offset < 0
}

class HistoryViewModel(
    savedState: SavedStateHandle,
    private val profiles: ProfileRepository,
    measurements: MeasurementRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val today: () -> LocalDate = { LocalDate.now(zone) },
) : ViewModel() {

    val metric: Metric = Metric.valueOf(checkNotNull(savedState.get<String>(ARG_METRIC)))

    private val period = MutableStateFlow(Period.DAYS)
    private val offset = MutableStateFlow(0)

    val state: StateFlow<HistoryUiState> = combine(
        profiles.profiles,
        profiles.selectedProfile,
        measurements.observe(metric),
        period,
        offset,
    ) { list, selected, readings, period, offset ->
        val buckets = bucketsFor(period, offset, today(), readings, zone)
        val start = buckets.first().start
        val end = buckets.last().end
        val inPeriod = readings.filter {
            val day = it.time.atZone(zone).toLocalDate()
            !day.isBefore(start) && !day.isAfter(end)
        }
        HistoryUiState(
            metric = metric,
            profiles = list,
            selected = selected,
            readings = readings,
            period = period,
            offset = offset,
            buckets = buckets,
            countInPeriod = inPeriod.size,
            average = inPeriod.takeIf { it.isNotEmpty() }?.map { it.value }?.average()?.roundToInt(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState(metric))

    fun setPeriod(value: Period) {
        period.value = value
        offset.value = 0
    }

    fun previous() = offset.update { it - 1 }

    fun next() = offset.update { if (it < 0) it + 1 else it }

    fun selectProfile(profile: Profile) {
        viewModelScope.launch { profiles.select(profile) }
    }

    fun addProfile(name: String, age: Int?, description: String) {
        viewModelScope.launch { profiles.add(name, age, description) }
    }

    companion object {
        const val ARG_METRIC = "metric"
    }
}
