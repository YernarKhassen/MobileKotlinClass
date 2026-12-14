package kz.khasen.skyspotter.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kz.khasen.skyspotter.model.GeoPoint
import kz.khasen.skyspotter.model.RadarSettings

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val city = stringPreferencesKey("city")
        val lat = doublePreferencesKey("lat")
        val lon = doublePreferencesKey("lon")
        val radius = doublePreferencesKey("radius_km")
        val notifyWatchlist = booleanPreferencesKey("notify_watchlist")
        val notifyNotable = booleanPreferencesKey("notify_notable")
        val backgroundPolling = booleanPreferencesKey("background_polling")
    }

    val settings: Flow<RadarSettings> = context.settingsStore.data.map { p ->
        val d = RadarSettings.Default
        RadarSettings(
            cityName = p[Keys.city] ?: d.cityName,
            center = GeoPoint(p[Keys.lat] ?: d.center.latitude, p[Keys.lon] ?: d.center.longitude),
            radiusKm = p[Keys.radius] ?: d.radiusKm,
            notifyWatchlist = p[Keys.notifyWatchlist] ?: d.notifyWatchlist,
            notifyNotable = p[Keys.notifyNotable] ?: d.notifyNotable,
            backgroundPolling = p[Keys.backgroundPolling] ?: d.backgroundPolling
        )
    }

    suspend fun current(): RadarSettings = settings.first()

    suspend fun setLocation(city: String, center: GeoPoint) {
        context.settingsStore.edit {
            it[Keys.city] = city
            it[Keys.lat] = center.latitude
            it[Keys.lon] = center.longitude
        }
    }

    suspend fun setRadius(radiusKm: Double) {
        context.settingsStore.edit { it[Keys.radius] = radiusKm.coerceIn(10.0, 300.0) }
    }

    suspend fun setNotifyWatchlist(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.notifyWatchlist] = enabled }
    }

    suspend fun setNotifyNotable(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.notifyNotable] = enabled }
    }

    suspend fun setBackgroundPolling(enabled: Boolean) {
        context.settingsStore.edit { it[Keys.backgroundPolling] = enabled }
    }
}
