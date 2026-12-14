package kz.khasen.skyspotter.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class AircraftCategory(val code: Int, val label: String, val notable: Boolean = false) {
    UNKNOWN(0, "Unknown"),
    NO_ADSB(1, "No ADS-B info"),
    LIGHT(2, "Light"),
    SMALL(3, "Small"),
    LARGE(4, "Large"),
    HIGH_VORTEX(5, "High-vortex large", notable = true),
    HEAVY(6, "Heavy", notable = true),
    HIGH_PERFORMANCE(7, "High performance", notable = true),
    ROTORCRAFT(8, "Rotorcraft", notable = true),
    GLIDER(9, "Glider"),
    LIGHTER_THAN_AIR(10, "Lighter than air", notable = true),
    PARACHUTIST(11, "Parachutist"),
    ULTRALIGHT(12, "Ultralight"),
    RESERVED(13, "Reserved"),
    UAV(14, "UAV", notable = true),
    SPACE(15, "Space vehicle", notable = true),
    EMERGENCY_VEHICLE(16, "Surface emergency vehicle"),
    SERVICE_VEHICLE(17, "Surface service vehicle"),
    POINT_OBSTACLE(18, "Point obstacle"),
    CLUSTER_OBSTACLE(19, "Cluster obstacle"),
    LINE_OBSTACLE(20, "Line obstacle");

    companion object {
        fun fromCode(code: Int?): AircraftCategory = entries.firstOrNull { it.code == code } ?: UNKNOWN
    }
}

data class Aircraft(
    val icao24: String,
    val callsign: String?,
    val originCountry: String,
    val latitude: Double?,
    val longitude: Double?,
    val baroAltitude: Double?,
    val geoAltitude: Double?,
    val onGround: Boolean,
    val velocity: Double?,
    val trueTrack: Double?,
    val verticalRate: Double?,
    val squawk: String?,
    val category: AircraftCategory,
    val lastContact: Long,
    val fetchedAt: Long
) {
    val displayName: String get() = callsign?.trim()?.takeIf { it.isNotEmpty() } ?: icao24.uppercase()
    val altitudeMeters: Double? get() = baroAltitude ?: geoAltitude
    val hasPosition: Boolean get() = latitude != null && longitude != null
    val isEmergency: Boolean get() = squawk == "7500" || squawk == "7600" || squawk == "7700"
}

data class GeoPoint(val latitude: Double, val longitude: Double)

data class BoundingBox(val minLat: Double, val minLon: Double, val maxLat: Double, val maxLon: Double)

fun GeoPoint.distanceKmTo(lat: Double, lon: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat - latitude)
    val dLon = Math.toRadians(lon - longitude)
    val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(latitude)) * cos(Math.toRadians(lat)) * sin(dLon / 2) * sin(dLon / 2)
    return r * 2 * atan2(sqrt(a), sqrt(1 - a))
}

fun GeoPoint.boundingBox(radiusKm: Double): BoundingBox {
    val dLat = radiusKm / 111.0
    val dLon = radiusKm / (111.0 * cos(Math.toRadians(latitude)).coerceAtLeast(0.01))
    return BoundingBox(latitude - dLat, longitude - dLon, latitude + dLat, longitude + dLon)
}

fun compassLabel(track: Double?): String {
    if (track == null) return "—"
    val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = (((track % 360) + 360) % 360 / 45.0).toInt().let { (it + (if ((track % 45) >= 22.5) 1 else 0)) % 8 }
    return dirs[idx]
}

data class Sighting(
    val id: Long,
    val icao24: String,
    val callsign: String,
    val originCountry: String,
    val category: AircraftCategory,
    val altitudeMeters: Double?,
    val distanceKm: Double?,
    val note: String,
    val spottedAt: Long,
    val ownerUid: String,
    val synced: Boolean,
    val remoteId: String?
)

data class WatchItem(
    val id: Long,
    val pattern: String,
    val label: String,
    val matchField: WatchField,
    val notify: Boolean,
    val ownerUid: String,
    val createdAt: Long,
    val lastMatchedAt: Long?
) {
    fun matches(aircraft: Aircraft): Boolean {
        val p = pattern.trim().uppercase()
        if (p.isEmpty()) return false
        return when (matchField) {
            WatchField.CALLSIGN -> aircraft.displayName.uppercase().startsWith(p)
            WatchField.ICAO24 -> aircraft.icao24.equals(p, ignoreCase = true)
            WatchField.COUNTRY -> aircraft.originCountry.uppercase().contains(p)
        }
    }
}

enum class WatchField(val label: String) { CALLSIGN("Callsign prefix"), ICAO24("ICAO24 hex"), COUNTRY("Origin country") }

data class UserProfile(
    val uid: String,
    val email: String,
    val displayName: String,
    val homeCity: String,
    val createdAt: Long,
    val sightingsSynced: Int,
    val lastSyncAt: Long?
)

data class RadarSettings(
    val cityName: String,
    val center: GeoPoint,
    val radiusKm: Double,
    val notifyWatchlist: Boolean,
    val notifyNotable: Boolean,
    val backgroundPolling: Boolean
) {
    companion object {
        val Default = RadarSettings("Almaty", GeoPoint(43.2389, 76.8897), 60.0, notifyWatchlist = true, notifyNotable = true, backgroundPolling = true)
        val Presets = listOf(
            "Almaty" to GeoPoint(43.2389, 76.8897),
            "Astana" to GeoPoint(51.1694, 71.4491),
            "Shymkent" to GeoPoint(42.3417, 69.5901),
            "Istanbul" to GeoPoint(41.0082, 28.9784),
            "Frankfurt" to GeoPoint(50.1109, 8.6821),
            "London" to GeoPoint(51.5072, -0.1276)
        )
    }
}
