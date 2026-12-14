package com.example.chs.ui.water

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.data.WaterLog
import com.example.chs.data.WaterRepository
import com.example.chs.data.local.WaterEntry
import com.example.chs.data.local.WaterSettings
import java.time.LocalDate
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class WaterState(val log: WaterLog, val day: LocalDate, val entries: List<WaterEntry>) {
    val total get() = entries.sumOf { it.ml }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class WaterViewModel(
    private val saved: SavedStateHandle,
    private val repository: WaterRepository,
) : ViewModel() {
    // null urmărește automat data curentă la miezul nopții.
    private val selected = saved.getStateFlow<Long?>("waterDay", null)
    val state = combine(repository.log, selected) { log, epoch ->
        log to (epoch?.let(LocalDate::ofEpochDay)?.coerceAtMost(log.today) ?: log.today)
    }.flatMapLatest { (log, day) ->
        repository.entries(log.settings.profileId, day).map { WaterState(log, day, it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun select(day: LocalDate) {
        saved["waterDay"] = day.takeIf { it < LocalDate.now() }?.toEpochDay()
    }

    fun add() {
        val current = state.value ?: return
        viewModelScope.launch { repository.add(current.log.settings, current.day) }
    }

    fun remove(entry: WaterEntry) {
        viewModelScope.launch { repository.remove(entry) }
    }

    fun save(settings: WaterSettings) {
        viewModelScope.launch { repository.save(settings) }
    }
}
