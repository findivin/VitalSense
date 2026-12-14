package com.example.chs.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.chs.model.Metric
import com.example.chs.model.Reading
import java.time.LocalDate
import java.time.ZoneId

/**
 * La prima instalare cream profilul personal si profilurile demonstrative,
 * cu un an de date simulate (util pentru a vedea graficele imediat).
 */
object SeedCallback : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) = seed(db)

    // Room apeleaza onDestructiveMigration dupa ce sterge tabelele, dar inainte sa le recreeze,
    // asa ca populam abia in onOpen, cand tabelele exista din nou.
    @Volatile
    private var seedAfterDestructiveMigration = false

    override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
        seedAfterDestructiveMigration = true
    }

    override fun onOpen(db: SupportSQLiteDatabase) {
        if (!seedAfterDestructiveMigration) return
        seedAfterDestructiveMigration = false
        db.beginTransaction()
        try {
            seed(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun seed(db: SupportSQLiteDatabase) {
        insertProfile(db, "Profil personal", null, "", isSample = false)

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        sampleProfiles.forEach { sample ->
            val id = insertProfile(db, sample.name, sample.age, sample.description, isSample = true)
            sampleReadings(sample, today, zone).forEach { insertMeasurement(db, id, Metric.PULSE, it) }
            sampleOxygenReadings(sample, today, zone).forEach { insertMeasurement(db, id, Metric.OXYGEN, it) }
        }
    }

    private fun insertProfile(db: SupportSQLiteDatabase, name: String, age: Int?, description: String, isSample: Boolean): Long =
        db.insert("profiles", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
            put("name", name)
            if (age != null) put("age", age) else putNull("age")
            put("description", description)
            put("is_sample", if (isSample) 1 else 0)
        })

    private fun insertMeasurement(db: SupportSQLiteDatabase, profileId: Long, metric: Metric, reading: Reading) {
        db.insert("measurements", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
            put("profile_id", profileId)
            put("metric", metric.name)
            put("value", reading.value)
            put("time", reading.time.toEpochMilli())
            put("source", reading.source.name)
        })
    }
}
