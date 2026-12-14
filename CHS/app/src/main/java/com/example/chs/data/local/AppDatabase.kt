package com.example.chs.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Baza de date locala (Room).
 *
 * Versiunile 1-4 au fost create manual cu SQLiteOpenHelper (clasa PulseStore).
 * Versiunea 5 este prima gestionata de Room; [MIGRATION_4_5] muta datele existente.
 */
@Database(
    entities = [ProfileEntity::class, MeasurementEntity::class, WaterEntry::class, WaterSettings::class],
    version = 6,
    autoMigrations = [AutoMigration(from = 5, to = 6)],
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun measurementDao(): MeasurementDao
    abstract fun waterDao(): WaterDao

    companion object {
        const val NAME = "pulse.db"

        fun build(context: Context, name: String = NAME): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .addMigrations(MIGRATION_4_5)
                // Versiunile 1-3 au existat doar in dezvoltare: le recream de la zero
                .fallbackToDestructiveMigrationFrom(dropAllTables = true, 1, 2, 3)
                .addCallback(SeedCallback)
                .build()
    }
}
