package de.weightbook.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WeightBookDao {

    @Query("SELECT * FROM profiles ORDER BY createdAtEpochMs ASC, id ASC")
    fun observeProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY createdAtEpochMs ASC, id ASC")
    suspend fun getAllProfiles(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfileById(profileId: Long): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: ProfileEntity)

    @Delete
    suspend fun deleteProfile(profile: ProfileEntity)

    @Query("SELECT * FROM weight_entries WHERE profileId = :profileId ORDER BY timestampEpochMs ASC, id ASC")
    fun observeEntriesForProfile(profileId: Long): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries WHERE profileId = :profileId ORDER BY timestampEpochMs ASC, id ASC")
    suspend fun getEntriesForProfile(profileId: Long): List<WeightEntryEntity>

    @Query("SELECT * FROM weight_entries WHERE profileId = :profileId ORDER BY timestampEpochMs DESC, id DESC LIMIT 1")
    suspend fun getLatestEntryForProfile(profileId: Long): WeightEntryEntity?

    @Query("SELECT * FROM weight_entries ORDER BY timestampEpochMs ASC, id ASC")
    suspend fun getAllEntries(): List<WeightEntryEntity>

    @Query("SELECT COUNT(*) FROM weight_entries WHERE profileId = :profileId AND timestampEpochMs >= :startMs AND timestampEpochMs < :endMs")
    suspend fun countEntriesInRange(profileId: Long, startMs: Long, endMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: WeightEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<WeightEntryEntity>)

    @Update
    suspend fun updateEntry(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)
}
