package com.example.chs.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.chs.model.Metric
import com.example.chs.model.Profile
import com.example.chs.model.Reading
import com.example.chs.model.Source
import java.time.Instant

/** O persoana monitorizata. Un profil are multe masuratori (relatie 1 - N). */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val age: Int?,
    val description: String,
    @ColumnInfo(name = "is_sample") val isSample: Boolean = false,
)

/**
 * O masuratoare de puls sau SpO2, de pe telefon sau de pe dispozitiv.
 * Stergerea unui profil sterge si masuratorile lui (CASCADE).
 */
@Entity(
    tableName = "measurements",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    // Interogarea obisnuita: "masuratorile profilului X pentru parametrul Y, ordonate dupa timp"
    indices = [Index(value = ["profile_id", "metric", "time"])],
)
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "profile_id") val profileId: Long,
    val metric: Metric,
    val value: Int,
    val time: Instant,
    val source: Source,
)

fun ProfileEntity.toModel() = Profile(id, name, age, description, isSample)
fun MeasurementEntity.toReading() = Reading(time, value, source)
