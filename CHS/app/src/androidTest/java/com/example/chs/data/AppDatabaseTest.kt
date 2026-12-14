package com.example.chs.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.chs.data.local.AppDatabase
import com.example.chs.data.local.MeasurementEntity
import com.example.chs.data.local.ProfileEntity
import com.example.chs.data.local.WaterEntry
import com.example.chs.data.local.WaterSettings
import com.example.chs.model.Metric
import com.example.chs.model.Source
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "app_database_test.db"

    @Before
    fun clean() { context.deleteDatabase(name) }

    @After
    fun cleanup() { context.deleteDatabase(name) }

    /** Baza de date exact cum o lasa vechea clasa PulseStore (versiunea 4). */
    private fun createLegacyVersion4() {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use { db ->
            db.execSQL("CREATE TABLE profiles (id INTEGER PRIMARY KEY, name TEXT NOT NULL, age INTEGER, description TEXT NOT NULL, is_sample INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("INSERT INTO profiles (id, name, description) VALUES (1, 'Profil personal', '')")
            db.execSQL("INSERT INTO profiles (id, name, age, description, is_sample) VALUES (2, 'Andrei Ionescu', 30, 'Alergător', 1)")
            db.execSQL("CREATE TABLE readings (id INTEGER PRIMARY KEY, time INTEGER NOT NULL, bpm INTEGER NOT NULL, profile_id INTEGER NOT NULL DEFAULT 1, source TEXT NOT NULL DEFAULT 'PHONE')")
            db.execSQL("CREATE TABLE oxygen_readings (id INTEGER PRIMARY KEY, time INTEGER NOT NULL, spo2 INTEGER NOT NULL, profile_id INTEGER NOT NULL, source TEXT NOT NULL DEFAULT 'PHONE')")
            db.execSQL("INSERT INTO readings (time, bpm, profile_id) VALUES (1000, 75, 1)")
            db.execSQL("INSERT INTO readings (time, bpm, profile_id, source) VALUES (2000, 68, 1, 'DEVICE')")
            db.execSQL("INSERT INTO readings (time, bpm, profile_id) VALUES (3000, 61, 2)")
            db.execSQL("INSERT INTO oxygen_readings (time, spo2, profile_id, source) VALUES (4000, 97, 1, 'DEVICE')")
            // Masuratoare orfana (profil inexistent): migrarea o ignora
            db.execSQL("INSERT INTO readings (time, bpm, profile_id) VALUES (5000, 99, 42)")
            db.version = 4
        }
    }

    @Test
    fun migrationFrom4KeepsProfilesAndMeasurementsWithSource() = runTest {
        createLegacyVersion4()
        // Room valideaza schema la deschidere: daca migrarea e gresita, testul arunca exceptie
        val db = AppDatabase.build(context, name)
        try {
            val profiles = db.profileDao().observeAll().first()
            assertEquals(listOf("Profil personal", "Andrei Ionescu"), profiles.map { it.name })
            assertTrue(profiles[1].isSample)

            val pulse = db.measurementDao().observe(1, Metric.PULSE).first()
            assertEquals(listOf(68, 75), pulse.map { it.value })
            assertEquals(listOf(Source.DEVICE, Source.PHONE), pulse.map { it.source })

            val oxygen = db.measurementDao().observe(1, Metric.OXYGEN).first()
            assertEquals(97, oxygen.single().value)
            assertEquals(Source.DEVICE, oxygen.single().source)

            assertEquals(61, db.measurementDao().observe(2, Metric.PULSE).first().single().value)
        } finally {
            db.close()
        }
    }

    @Test
    fun waterSurvivesReopeningAndIsIsolatedByProfileAndDay() = runTest {
        createLegacyVersion4()
        val db = AppDatabase.build(context, name)
        val settings = WaterSettings(1, goal = 1800, cup = 300)
        try {
            val water = db.waterDao()
            water.save(settings)
            for (id in listOf(1L, 1L, 2L)) water.add(WaterEntry(profileId = id, day = 5, minute = 60, ml = 250))
            water.add(WaterEntry(profileId = 1, day = 6, minute = 60, ml = 300))
        } finally {
            db.close()
        }
        val reopened = AppDatabase.build(context, name)
        try {
            val water = reopened.waterDao()
            assertEquals(settings, water.settings(1).first())
            assertEquals(null, water.settings(2).first())
            assertEquals(mapOf(5L to 500, 6L to 300), water.totals(1).first().associate { it.day to it.total })
            water.remove(water.entries(1, 5).first().first())
            assertEquals(1, water.entries(1, 5).first().size)
            reopened.openHelper.writableDatabase.execSQL("DELETE FROM profiles WHERE id = 1")
            assertTrue(water.totals(1).first().isEmpty())
            assertEquals(250, water.totals(2).first().single().total)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun freshInstallSeedsPersonalAndSampleProfilesWithAYearOfData() = runTest {
        val db = AppDatabase.build(context, name)
        try {
            val profiles = db.profileDao().observeAll().first()
            assertEquals(6, profiles.size)
            assertEquals("Profil personal", profiles.first().name)
            assertTrue(db.measurementDao().observe(profiles.first().id, Metric.PULSE).first().isEmpty())

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val days = ChronoUnit.DAYS.between(today.minusYears(1), today).toInt()
            profiles.drop(1).forEach { profile ->
                assertTrue(profile.isSample)
                Metric.entries.forEach { metric ->
                    val dates = db.measurementDao().observe(profile.id, metric).first()
                        .map { it.time.atZone(zone).toLocalDate() }.toSet()
                    assertEquals("${profile.name} $metric", days, dates.size)
                    assertEquals(today, dates.max())
                }
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun measurementsAreSeparatedByMetricAndProfileAndDeletedWithProfile() = runTest {
        val db = AppDatabase.build(context, name)
        try {
            val id = db.profileDao().insert(ProfileEntity(name = "Test", age = 35, description = ""))
            val dao = db.measurementDao()
            dao.insert(MeasurementEntity(profileId = id, metric = Metric.PULSE, value = 80, time = Instant.ofEpochMilli(1_000), source = Source.PHONE))
            dao.insert(MeasurementEntity(profileId = id, metric = Metric.OXYGEN, value = 96, time = Instant.ofEpochMilli(2_000), source = Source.DEVICE))
            dao.insert(MeasurementEntity(profileId = id, metric = Metric.OXYGEN, value = 98, time = Instant.ofEpochMilli(3_000), source = Source.PHONE))

            assertEquals(listOf(80), dao.observe(id, Metric.PULSE).first().map { it.value })
            assertEquals(listOf(98, 96), dao.observe(id, Metric.OXYGEN).first().map { it.value })
            assertEquals(98, dao.observeLatest(id, Metric.OXYGEN).first()?.value)

            // Cheia straina cu CASCADE: stergerea profilului sterge si masuratorile
            db.openHelper.writableDatabase.execSQL("DELETE FROM profiles WHERE id = $id")
            assertTrue(dao.observe(id, Metric.OXYGEN).first().isEmpty())
        } finally {
            db.close()
        }
    }
}
