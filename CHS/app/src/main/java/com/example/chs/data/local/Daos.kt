package com.example.chs.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.chs.model.Metric
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    /** Flow: UI-ul se actualizeaza singur cand se adauga un profil. */
    @Query("SELECT * FROM profiles ORDER BY id ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    @Query("UPDATE profiles SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements WHERE profile_id = :profileId AND metric = :metric ORDER BY time DESC")
    fun observe(profileId: Long, metric: Metric): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements WHERE profile_id = :profileId AND metric = :metric ORDER BY time DESC LIMIT 1")
    fun observeLatest(profileId: Long, metric: Metric): Flow<MeasurementEntity?>

    @Insert
    suspend fun insert(measurement: MeasurementEntity): Long
}
