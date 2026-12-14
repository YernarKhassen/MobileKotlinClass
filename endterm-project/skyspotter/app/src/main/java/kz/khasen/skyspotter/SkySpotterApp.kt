package kz.khasen.skyspotter

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kz.khasen.skyspotter.data.auth.AuthRepository
import kz.khasen.skyspotter.data.local.AppDatabase
import kz.khasen.skyspotter.data.prefs.SettingsRepository
import kz.khasen.skyspotter.data.remote.RetrofitClient
import kz.khasen.skyspotter.data.repository.LogbookRepository
import kz.khasen.skyspotter.data.repository.RadarRepository
import kz.khasen.skyspotter.data.repository.WatchlistRepository
import kz.khasen.skyspotter.notifications.NotificationHelper
import kz.khasen.skyspotter.work.RadarPollWorker

class SkySpotterApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val authRepository: AuthRepository by lazy { AuthRepository() }
    val radarRepository: RadarRepository by lazy { RadarRepository(RetrofitClient.openSkyApi, database.aircraftDao(), database.radarMetaDao(), settingsRepository) }
    val logbookRepository: LogbookRepository by lazy { LogbookRepository(database.sightingDao()) }
    val watchlistRepository: WatchlistRepository by lazy { WatchlistRepository(database.watchlistDao()) }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        appScope.launch {
            if (settingsRepository.current().backgroundPolling) RadarPollWorker.schedule(this@SkySpotterApp)
        }
    }
}
