package com.example.chs.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// Păstrăm ziua și ora locală ale paharului chiar dacă se schimbă fusul orar.
@Entity(
    tableName = "water_entries",
    foreignKeys = [ForeignKey(ProfileEntity::class, ["id"], ["profileId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("profileId", "day")],
)
data class WaterEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val day: Long,
    val minute: Int,
    val ml: Int,
)

@Entity(
    tableName = "water_settings",
    foreignKeys = [ForeignKey(ProfileEntity::class, ["id"], ["profileId"], onDelete = ForeignKey.CASCADE)],
)
data class WaterSettings(
    @PrimaryKey val profileId: Long,
    val goal: Int = 2000,
    val cup: Int = 250,
)

data class DailyWater(val day: Long, val total: Int)

@Dao
interface WaterDao {
    @Query("SELECT * FROM water_settings WHERE profileId = :profileId")
    fun settings(profileId: Long): Flow<WaterSettings?>

    @Upsert
    suspend fun save(settings: WaterSettings)

    @Query("SELECT * FROM water_entries WHERE profileId = :profileId AND day = :day ORDER BY minute DESC, id DESC")
    fun entries(profileId: Long, day: Long): Flow<List<WaterEntry>>

    @Query("SELECT day, SUM(ml) AS total FROM water_entries WHERE profileId = :profileId GROUP BY day")
    fun totals(profileId: Long): Flow<List<DailyWater>>

    @Insert
    suspend fun add(entry: WaterEntry)

    @Delete
    suspend fun remove(entry: WaterEntry)
}
