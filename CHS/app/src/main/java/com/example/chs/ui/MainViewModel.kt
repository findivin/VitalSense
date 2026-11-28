package com.example.chs.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.data.ThemeMode
import com.example.chs.data.UserPreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Ce are nevoie activitatea inainte sa afiseze ceva: tema si daca aratam ghidul de inceput. */
data class AppStartState(val onboardingDone: Boolean, val themeMode: ThemeMode)

class MainViewModel(preferences: UserPreferencesRepository) : ViewModel() {

    /** null cat timp setarile se citesc de pe disc; Splash Screen ramane vizibil pana atunci. */
    val state: StateFlow<AppStartState?> = combine(preferences.onboardingDone, preferences.themeMode, ::AppStartState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
