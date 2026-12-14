package kz.khasen.skyspotter.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "aircraft")
data class AircraftEntity(
    @PrimaryKey val icao24: String,
    val callsign: String?,
    @ColumnInfo(name = "origin_country") val originCountry: String,
    val latitude: Double?,
    val longitude: Double?,
    @ColumnInfo(name = "baro_altitude") val baroAltitude: Double?,
    @ColumnInfo(name = "geo_altitude") val geoAltitude: Double?,
    @ColumnInfo(name = "on_ground") val onGround: Boolean,
    val velocity: Double?,
    @ColumnInfo(name = "true_track") val trueTrack: Double?,
    @ColumnInfo(name = "vertical_rate") val verticalRate: Double?,
    val squawk: String?,
    val category: Int,
    @ColumnInfo(name = "last_contact") val lastContact: Long,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    @ColumnInfo(name = "distance_km") val distanceKm: Double?
)

@Entity(
    tableName = "sightings",
    indices = [Index("icao24"), Index("owner_uid"), Index("spotted_at")]
)
data class SightingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val icao24: String,
    val callsign: String,
    @ColumnInfo(name = "origin_country") val originCountry: String,
    val category: Int,
    @ColumnInfo(name = "altitude_m") val altitudeMeters: Double?,
    @ColumnInfo(name = "distance_km") val distanceKm: Double?,
    val note: String,
    @ColumnInfo(name = "spotted_at") val spottedAt: Long,
    @ColumnInfo(name = "owner_uid") val ownerUid: String,
    val synced: Boolean = false,
    @ColumnInfo(name = "remote_id") val remoteId: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = spottedAt
)

@Entity(tableName = "watchlist", indices = [Index("owner_uid")])
data class WatchItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String,
    val label: String,
    @ColumnInfo(name = "match_field") val matchField: String,
    val notify: Boolean = true,
    @ColumnInfo(name = "owner_uid") val ownerUid: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "last_matched_at") val lastMatchedAt: Long? = null
)

data class AircraftWithSightings(
    @Embedded val aircraft: AircraftEntity,
    @Relation(parentColumn = "icao24", entityColumn = "icao24") val sightings: List<SightingEntity>
)

@Entity(tableName = "radar_meta")
data class RadarMetaEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "last_fetch_at") val lastFetchAt: Long,
    @ColumnInfo(name = "last_fetch_ok") val lastFetchOk: Boolean,
    @ColumnInfo(name = "last_error") val lastError: String?,
    @ColumnInfo(name = "center_lat") val centerLat: Double,
    @ColumnInfo(name = "center_lon") val centerLon: Double,
    @ColumnInfo(name = "radius_km") val radiusKm: Double,
    @ColumnInfo(name = "aircraft_count") val aircraftCount: Int
)
