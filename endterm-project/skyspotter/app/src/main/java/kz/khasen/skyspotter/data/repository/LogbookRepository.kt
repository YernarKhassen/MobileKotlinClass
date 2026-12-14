package kz.khasen.skyspotter.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kz.khasen.skyspotter.data.local.SightingDao
import kz.khasen.skyspotter.data.local.SightingEntity
import kz.khasen.skyspotter.data.local.toDomain
import kz.khasen.skyspotter.model.Aircraft
import kz.khasen.skyspotter.model.Sighting

class LogbookRepository(private val dao: SightingDao) {

    fun sightings(ownerUid: String): Flow<List<Sighting>> = dao.observeForOwner(ownerUid).map { l -> l.map { it.toDomain() } }
    fun sighting(id: Long): Flow<Sighting?> = dao.observeById(id).map { it?.toDomain() }
    fun count(ownerUid: String): Flow<Int> = dao.observeCount(ownerUid)
    fun unsyncedCount(ownerUid: String): Flow<Int> = dao.observeUnsyncedCount(ownerUid)

    suspend fun logSighting(ownerUid: String, aircraft: Aircraft, distanceKm: Double?, note: String): Long {
        val now = System.currentTimeMillis()
        return dao.insert(
            SightingEntity(
                icao24 = aircraft.icao24,
                callsign = aircraft.displayName,
                originCountry = aircraft.originCountry,
                category = aircraft.category.code,
                altitudeMeters = aircraft.altitudeMeters,
                distanceKm = distanceKm,
                note = note.trim(),
                spottedAt = now,
                ownerUid = ownerUid,
                updatedAt = now
            )
        )
    }

    suspend fun updateNote(id: Long, note: String, callsign: String): Boolean {
        val existing = dao.getById(id) ?: return false
        dao.update(existing.copy(note = note.trim(), callsign = callsign.trim().ifEmpty { existing.callsign }, synced = false, updatedAt = System.currentTimeMillis()))
        return true
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun unsynced(ownerUid: String): List<SightingEntity> = dao.unsyncedForOwner(ownerUid)

    suspend fun markSynced(id: Long, remoteId: String) = dao.markSynced(id, remoteId)
}
