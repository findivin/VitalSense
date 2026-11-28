package com.example.chs.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Tema aleasa in Setari. */
enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Luminoasă"),
    DARK("Întunecată"),
}

/**
 * Setarile utilizatorului (DataStore). Potrivit pentru valori mici cheie-valoare;
 * masuratorile stau in Room.
 */
class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    val selectedProfileId: Flow<Long> = dataStore.data.map { it[SELECTED_PROFILE] ?: DEFAULT_PROFILE_ID }

    /** true dupa ce utilizatorul a parcurs ghidul de inceput (Onboarding). */
    val onboardingDone: Flow<Boolean> = dataStore.data.map { it[ONBOARDING_DONE] ?: false }

    val themeMode: Flow<ThemeMode> = dataStore.data.map { prefs ->
        ThemeMode.entries.firstOrNull { it.name == prefs[THEME_MODE] } ?: ThemeMode.SYSTEM
    }

    suspend fun setSelectedProfileId(id: Long) {
        dataStore.edit { it[SELECTED_PROFILE] = id }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        dataStore.edit { it[ONBOARDING_DONE] = done }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    companion object {
        /** Aceeasi cheie ca in vechiul SharedPreferences, ca migrarea sa o preia. */
        val SELECTED_PROFILE = longPreferencesKey("selected_profile")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        const val DEFAULT_PROFILE_ID = 1L
    }
}
