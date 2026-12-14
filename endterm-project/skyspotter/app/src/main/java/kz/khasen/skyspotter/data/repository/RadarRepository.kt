package kz.khasen.skyspotter.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kz.khasen.skyspotter.data.local.AircraftDao
import kz.khasen.skyspotter.data.local.RadarMetaDao
import kz.khasen.skyspotter.data.local.RadarMetaEntity
import kz.khasen.skyspotter.data.local.toDomain
import kz.khasen.skyspotter.data.local.toEntity
import kz.khasen.skyspotter.data.prefs.SettingsRepository
import kz.khasen.skyspotter.data.remote.OpenSkyApi
import kz.khasen.skyspotter.data.remote.vectors
import kz.khasen.skyspotter.model.Aircraft
import kz.khasen.skyspotter.model.RadarSettings
import kz.khasen.skyspotter.model.boundingBox
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class RadarMeta(
    val lastFetchAt: Long,
    val lastFetchOk: Boolean,
    val lastError: String?,
    val cityCenterLat: Double,
    val cityCenterLon: Double,
    val radiusKm: Double,
    val aircraftCount: Int
)

sealed interface RefreshResult {
    data class Success(val count: Int, val aircraft: List<Aircraft>) : RefreshResult
    data class Failure(val message: String, val retryable: Boolean, val rateLimited: Boolean = false) : RefreshResult
}

class RadarRepository(
    private val api: OpenSkyApi,
    private val aircraftDao: AircraftDao,
    private val metaDao: RadarMetaDao,
    private val settings: SettingsRepository
) {
    val aircraft: Flow<List<Aircraft>> = aircraftDao.observeAll().map { list -> list.map { it.toDomain() } }
    val meta: Flow<RadarMeta?> = metaDao.observe().map { it?.toMeta() }

    fun aircraft(icao24: String): Flow<Aircraft?> = aircraftDao.observeByIcao(icao24).map { it?.toDomain() }

    suspend fun isCacheFresh(maxAgeMs: Long = 60_000L): Boolean {
        val meta = metaDao.get() ?: return false
        return meta.lastFetchOk && System.currentTimeMillis() - meta.lastFetchAt < maxAgeMs
    }

    suspend fun refresh(force: Boolean = false): RefreshResult = withContext(Dispatchers.IO) {
        val current = settings.current()
        val cached = metaDao.get()
        val sameArea = cached != null && cached.centerLat == current.center.latitude &&
            cached.centerLon == current.center.longitude && cached.radiusKm == current.radiusKm
        if (!force && sameArea && isCacheFresh()) {
            return@withContext RefreshResult.Success(cached.aircraftCount, aircraftDao.getAll().map { it.toDomain() })
        }
        fetchAndStore(current)
    }

    private suspend fun fetchAndStore(settings: RadarSettings): RefreshResult {
        val box = settings.center.boundingBox(settings.radiusKm)
        val now = System.currentTimeMillis()
        return try {
            val response = api.getStates(box.minLat, box.minLon, box.maxLat, box.maxLon)
            val entities = response.vectors()
                .filter { it.latitude != null && it.longitude != null }
                .map { it.toEntity(settings.center, now) }
                .filter { (it.distanceKm ?: Double.MAX_VALUE) <= settings.radiusKm }
            aircraftDao.replaceAll(entities)
            metaDao.upsert(RadarMetaEntity(1, now, true, null, settings.center.latitude, settings.center.longitude, settings.radiusKm, entities.size))
            RefreshResult.Success(entities.size, entities.map { it.toDomain() })
        } catch (e: Exception) {
            val failure = mapError(e)
            metaDao.upsert(
                RadarMetaEntity(
                    1, now, false, failure.message,
                    settings.center.latitude, settings.center.longitude, settings.radiusKm,
                    metaDao.get()?.aircraftCount ?: 0
                )
            )
            failure
        }
    }

    private fun mapError(e: Exception): RefreshResult.Failure = when (e) {
        is HttpException -> when (e.code()) {
            429 -> RefreshResult.Failure("OpenSky rate limit reached. Anonymous access allows a limited number of requests per day — try again in a few minutes.", retryable = true, rateLimited = true)
            in 500..599 -> RefreshResult.Failure("OpenSky server error (${e.code()}). Try again shortly.", retryable = true)
            else -> RefreshResult.Failure("Server returned ${e.code()} ${e.message()}", retryable = false)
        }
        is UnknownHostException -> RefreshResult.Failure("No internet connection. Showing the last cached radar.", retryable = true)
        is SocketTimeoutException -> RefreshResult.Failure("The server took too long to respond.", retryable = true)
        is IOException -> RefreshResult.Failure("Network error: ${e.message ?: "connection failed"}", retryable = true)
        else -> RefreshResult.Failure("Unexpected error: ${e.message ?: e::class.simpleName}", retryable = false)
    }

    private fun RadarMetaEntity.toMeta() = RadarMeta(lastFetchAt, lastFetchOk, lastError, centerLat, centerLon, radiusKm, aircraftCount)
}
