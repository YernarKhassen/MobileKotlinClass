package kz.khasen.skyspotter.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AircraftDao {
    @Query("SELECT * FROM aircraft ORDER BY distance_km IS NULL, distance_km")
    fun observeAll(): Flow<List<AircraftEntity>>

    @Query("SELECT * FROM aircraft WHERE icao24 = :icao24")
    fun observeByIcao(icao24: String): Flow<AircraftEntity?>

    @Transaction
    @Query("SELECT * FROM aircraft WHERE icao24 = :icao24")
    fun observeWithSightings(icao24: String): Flow<AircraftWithSightings?>

    @Query("SELECT * FROM aircraft")
    suspend fun getAll(): List<AircraftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AircraftEntity>)

    @Query("DELETE FROM aircraft")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(items: List<AircraftEntity>) {
        clear()
        upsertAll(items)
    }
}

@Dao
interface RadarMetaDao {
    @Query("SELECT * FROM radar_meta WHERE id = 1")
    fun observe(): Flow<RadarMetaEntity?>

    @Query("SELECT * FROM radar_meta WHERE id = 1")
    suspend fun get(): RadarMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(meta: RadarMetaEntity)
}

@Dao
interface SightingDao {
    @Query("SELECT * FROM sightings WHERE owner_uid = :ownerUid ORDER BY spotted_at DESC")
    fun observeForOwner(ownerUid: String): Flow<List<SightingEntity>>

    @Query("SELECT * FROM sightings WHERE id = :id")
    fun observeById(id: Long): Flow<SightingEntity?>

    @Query("SELECT * FROM sightings WHERE id = :id")
    suspend fun getById(id: Long): SightingEntity?

    @Query("SELECT * FROM sightings WHERE owner_uid = :ownerUid AND synced = 0")
    suspend fun unsyncedForOwner(ownerUid: String): List<SightingEntity>

    @Query("SELECT COUNT(*) FROM sightings WHERE owner_uid = :ownerUid")
    fun observeCount(ownerUid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM sightings WHERE owner_uid = :ownerUid AND synced = 0")
    fun observeUnsyncedCount(ownerUid: String): Flow<Int>

    @Insert
    suspend fun insert(sighting: SightingEntity): Long

    @Update
    suspend fun update(sighting: SightingEntity)

    @Query("UPDATE sightings SET synced = 1, remote_id = :remoteId WHERE id = :id")
    suspend fun markSynced(id: Long, remoteId: String)

    @Query("DELETE FROM sightings WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface WatchlistDao {
    @Query("SELECT * FROM watchlist WHERE owner_uid = :ownerUid ORDER BY created_at DESC")
    fun observeForOwner(ownerUid: String): Flow<List<WatchItemEntity>>

    @Query("SELECT * FROM watchlist WHERE owner_uid = :ownerUid AND notify = 1")
    suspend fun notifiableForOwner(ownerUid: String): List<WatchItemEntity>

    @Query("SELECT * FROM watchlist WHERE id = :id")
    suspend fun getById(id: Long): WatchItemEntity?

    @Insert
    suspend fun insert(item: WatchItemEntity): Long

    @Update
    suspend fun update(item: WatchItemEntity)

    @Query("UPDATE watchlist SET last_matched_at = :at WHERE id = :id")
    suspend fun markMatched(id: Long, at: Long)

    @Query("DELETE FROM watchlist WHERE id = :id")
    suspend fun delete(id: Long)
}
