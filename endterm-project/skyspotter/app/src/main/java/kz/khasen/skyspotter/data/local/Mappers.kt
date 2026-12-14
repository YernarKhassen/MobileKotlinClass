package kz.khasen.skyspotter.data.local

import kz.khasen.skyspotter.data.remote.StateVectorDto
import kz.khasen.skyspotter.model.Aircraft
import kz.khasen.skyspotter.model.AircraftCategory
import kz.khasen.skyspotter.model.GeoPoint
import kz.khasen.skyspotter.model.Sighting
import kz.khasen.skyspotter.model.WatchField
import kz.khasen.skyspotter.model.WatchItem
import kz.khasen.skyspotter.model.distanceKmTo

fun StateVectorDto.toEntity(center: GeoPoint, fetchedAt: Long): AircraftEntity = AircraftEntity(
    icao24 = icao24,
    callsign = callsign,
    originCountry = originCountry,
    latitude = latitude,
    longitude = longitude,
    baroAltitude = baroAltitude,
    geoAltitude = geoAltitude,
    onGround = onGround,
    velocity = velocity,
    trueTrack = trueTrack,
    verticalRate = verticalRate,
    squawk = squawk,
    category = category ?: 0,
    lastContact = lastContact,
    fetchedAt = fetchedAt,
    distanceKm = if (latitude != null && longitude != null) center.distanceKmTo(latitude, longitude) else null
)

fun AircraftEntity.toDomain(): Aircraft = Aircraft(
    icao24 = icao24,
    callsign = callsign,
    originCountry = originCountry,
    latitude = latitude,
    longitude = longitude,
    baroAltitude = baroAltitude,
    geoAltitude = geoAltitude,
    onGround = onGround,
    velocity = velocity,
    trueTrack = trueTrack,
    verticalRate = verticalRate,
    squawk = squawk,
    category = AircraftCategory.fromCode(category),
    lastContact = lastContact,
    fetchedAt = fetchedAt
)

fun SightingEntity.toDomain(): Sighting = Sighting(
    id = id,
    icao24 = icao24,
    callsign = callsign,
    originCountry = originCountry,
    category = AircraftCategory.fromCode(category),
    altitudeMeters = altitudeMeters,
    distanceKm = distanceKm,
    note = note,
    spottedAt = spottedAt,
    ownerUid = ownerUid,
    synced = synced,
    remoteId = remoteId
)

fun WatchItemEntity.toDomain(): WatchItem = WatchItem(
    id = id,
    pattern = pattern,
    label = label,
    matchField = runCatching { WatchField.valueOf(matchField) }.getOrDefault(WatchField.CALLSIGN),
    notify = notify,
    ownerUid = ownerUid,
    createdAt = createdAt,
    lastMatchedAt = lastMatchedAt
)
