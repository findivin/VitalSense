package com.example.chs.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.chs.ble.VitalSenseRepository
import com.example.chs.data.MeasurementRepository
import com.example.chs.data.ProfileRepository
import com.example.chs.data.UserPreferencesRepository
import com.example.chs.data.WaterRepository
import com.example.chs.data.local.AppDatabase
import com.example.chs.sensors.PhoneSensors
import com.example.chs.reminders.ReminderScheduler

/**
 * Injectarea dependentelor, facuta manual: un singur loc unde se construiesc
 * baza de date, repository-urile si sursele de date. ViewModel-urile primesc
 * de aici ce le trebuie (vezi AppViewModelFactory).
 *
 * Pentru o aplicatie de dimensiunea asta e mai simplu decat Hilt si nu cere
 * generare de cod; se poate trece la Hilt mai tarziu fara schimbari in ViewModel-uri.
 */
interface AppContainer {
    val profiles: ProfileRepository
    val measurements: MeasurementRepository
    val water: WaterRepository
    val preferences: UserPreferencesRepository
    val reminders: ReminderScheduler
    val vitalSense: VitalSenseRepository
    val phoneSensors: PhoneSensors
}

class DefaultAppContainer(
    context: Context,
    databaseName: String = AppDatabase.NAME,
    preferencesName: String = "user_prefs",
    /** Vechiul SharedPreferences din care preluam setarile; null in teste. */
    legacyPreferencesName: String? = "profiles",
) : AppContainer {

    private val appContext = context.applicationContext

    private val database: AppDatabase by lazy { AppDatabase.build(appContext, databaseName) }

    private val dataStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(
            // Preluam profilul selectat din vechiul SharedPreferences "profiles"
            migrations = listOfNotNull(
                legacyPreferencesName?.let { SharedPreferencesMigration(appContext, it, setOf("selected_profile")) }
            ),
            produceFile = { appContext.preferencesDataStoreFile(preferencesName) },
        )
    }

    override val preferences by lazy { UserPreferencesRepository(dataStore) }
    override val reminders by lazy { ReminderScheduler(appContext, preferences) }
    override val profiles by lazy { ProfileRepository(database.profileDao(), preferences) }
    override val water by lazy { WaterRepository(database.waterDao(), profiles) }
    override val measurements by lazy { MeasurementRepository(database.measurementDao(), profiles) }
    override val vitalSense: VitalSenseRepository by lazy { VitalSenseRepository.get(appContext) }
    override val phoneSensors by lazy { PhoneSensors(appContext) }
}
