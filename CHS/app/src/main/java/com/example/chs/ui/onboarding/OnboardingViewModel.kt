package com.example.chs.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chs.data.UserPreferencesRepository
import kotlinx.coroutines.launch

class OnboardingViewModel(private val preferences: UserPreferencesRepository) : ViewModel() {

    /** Salveaza ca ghidul a fost parcurs, apoi apeleaza [onDone] (navigare spre Acasa). */
    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            preferences.setOnboardingDone(true)
            onDone()
        }
    }
}
