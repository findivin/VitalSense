package com.example.chs.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.ble.ConnectionState
import com.example.chs.ble.VitalSenseRepository
import com.example.chs.data.ProfileRepository
import com.example.chs.data.ThemeMode
import com.example.chs.data.UserPreferencesRepository
import com.example.chs.model.Profile
import com.example.chs.domain.Reminder
import com.example.chs.reminders.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val profiles: List<Profile> = emptyList(),
    val selected: Profile? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val device: ConnectionState = ConnectionState.Idle,
    val reminders: List<Reminder> = emptyList(),
)

class SettingsViewModel(
    private val preferences: UserPreferencesRepository,
    private val profiles: ProfileRepository,
    private val vitalSense: VitalSenseRepository,
    private val scheduler: ReminderScheduler,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = combine(
        profiles.profiles,
        profiles.selectedProfile,
        preferences.themeMode,
        vitalSense.connectionState,
        preferences.reminders,
        ::SettingsUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun selectProfile(profile: Profile) {
        viewModelScope.launch { profiles.select(profile) }
    }

    fun addProfile(name: String, age: Int?, description: String) {
        viewModelScope.launch { profiles.add(name, age, description) }
    }

    fun renameProfile(profile: Profile, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { profiles.rename(profile, name) }
    }

    fun disconnectDevice() = vitalSense.disconnect()

    fun updateReminder(old: Reminder?, new: Reminder?) = scheduler.update(old, new)
    fun refreshReminders() = scheduler.refresh()

    /** Afiseaza din nou ghidul de inceput; [onDone] e apelat dupa salvare. */
    fun replayOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            preferences.setOnboardingDone(false)
            onDone()
        }
    }
}
