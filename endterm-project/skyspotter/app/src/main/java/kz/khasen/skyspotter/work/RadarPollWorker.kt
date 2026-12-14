package kz.khasen.skyspotter.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kz.khasen.skyspotter.SkySpotterApp
import kz.khasen.skyspotter.data.repository.RefreshResult
import kz.khasen.skyspotter.notifications.NotificationHelper
import java.util.concurrent.TimeUnit

class RadarPollWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SkySpotterApp
        val settings = app.settingsRepository.current()
        if (!settings.backgroundPolling) return Result.success()

        val previous = app.radarRepository.aircraft.first().map { it.icao24 }.toSet()
        return when (val result = app.radarRepository.refresh(force = true)) {
            is RefreshResult.Success -> {
                val uid = app.authRepository.currentUid
                val watchlist = if (uid != null) app.watchlistRepository.notifiable(uid) else emptyList()
                val alerts = AlertEvaluator.evaluate(previous, result.aircraft, watchlist, settings)
                alerts.take(MAX_ALERTS_PER_RUN).forEach { alert ->
                    NotificationHelper.showRadarAlert(applicationContext, alert)
                    alert.watchItemId?.let { app.watchlistRepository.markMatched(it, System.currentTimeMillis()) }
                }
                Result.success()
            }
            is RefreshResult.Failure -> if (result.retryable && runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val UNIQUE_NAME = "radar_poll"
        private const val MAX_ALERTS_PER_RUN = 3

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RadarPollWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .setRequiresBatteryNotLow(true)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
        }
    }
}
