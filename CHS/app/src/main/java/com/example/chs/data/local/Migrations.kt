package com.example.chs.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * De la schema scrisa manual (v4) la schema Room (v5).
 *
 * v4: profiles + doua tabele separate, readings (puls) si oxygen_readings (SpO2).
 * v5: profiles + un singur tabel measurements, cu coloana metric si cheie straina spre profiles.
 *
 * Instructiunile CREATE sunt copiate exact din app/schemas/.../5.json, ca Room sa
 * recunoasca tabelele la validare.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `profiles_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `age` INTEGER, `description` TEXT NOT NULL, `is_sample` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT INTO profiles_new (id, name, age, description, is_sample) " +
                "SELECT id, name, age, description, is_sample FROM profiles"
        )
        db.execSQL("DROP TABLE profiles")
        db.execSQL("ALTER TABLE profiles_new RENAME TO profiles")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `measurements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`profile_id` INTEGER NOT NULL, `metric` TEXT NOT NULL, `value` INTEGER NOT NULL, " +
                "`time` INTEGER NOT NULL, `source` TEXT NOT NULL, " +
                "FOREIGN KEY(`profile_id`) REFERENCES `profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_measurements_profile_id_metric_time` " +
                "ON `measurements` (`profile_id`, `metric`, `time`)"
        )
        // Copiem doar masuratorile care au un profil existent (cheia straina o cere)
        db.execSQL(
            "INSERT INTO measurements (profile_id, metric, value, time, source) " +
                "SELECT profile_id, 'PULSE', bpm, time, source FROM readings " +
                "WHERE profile_id IN (SELECT id FROM profiles)"
        )
        db.execSQL(
            "INSERT INTO measurements (profile_id, metric, value, time, source) " +
                "SELECT profile_id, 'OXYGEN', spo2, time, source FROM oxygen_readings " +
                "WHERE profile_id IN (SELECT id FROM profiles)"
        )
        db.execSQL("DROP TABLE readings")
        db.execSQL("DROP TABLE oxygen_readings")
    }
}
