package kz.khasen.skyspotter.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kz.khasen.skyspotter.SkySpotterApp
import kz.khasen.skyspotter.notifications.NotificationHelper
import java.util.concurrent.TimeUnit

class LogbookSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as SkySpotterApp
        val uid = app.authRepository.currentUid ?: return Result.success(workDataOf(KEY_UPLOADED to 0))
        val pending = app.logbookRepository.unsynced(uid)
        if (pending.isEmpty()) {
            if (inputData.getBoolean(KEY_NOTIFY, false)) NotificationHelper.showSyncResult(applicationContext, 0, failed = false)
            return Result.success(workDataOf(KEY_UPLOADED to 0))
        }

        var uploaded = 0
        return try {
            for (sighting in pending) {
                val remoteId = app.authRepository.uploadSighting(
                    uid, sighting.id,
                    mapOf(
                        "icao24" to sighting.icao24,
                        "callsign" to sighting.callsign,
                        "originCountry" to sighting.originCountry,
                        "category" to sighting.category,
                        "altitudeMeters" to sighting.altitudeMeters,
                        "distanceKm" to sighting.distanceKm,
                        "note" to sighting.note,
                        "spottedAt" to sighting.spottedAt,
                        "updatedAt" to sighting.updatedAt
                    )
                )
                app.logbookRepository.markSynced(sighting.id, remoteId)
                uploaded++
            }
            app.authRepository.bumpSyncStats(uid, uploaded)
            NotificationHelper.showSyncResult(applicationContext, uploaded, failed = false)
            Result.success(workDataOf(KEY_UPLOADED to uploaded))
        } catch (e: Exception) {
            if (runAttemptCount < 4) {
                Result.retry()
            } else {
                NotificationHelper.showSyncResult(applicationContext, uploaded, failed = true)
                Result.failure(workDataOf(KEY_UPLOADED to uploaded, KEY_ERROR to (e.message ?: "sync failed")))
            }
        }
    }

    companion object {
        const val UNIQUE_NAME = "logbook_sync"
        const val KEY_UPLOADED = "uploaded"
        const val KEY_ERROR = "error"
        const val KEY_NOTIFY = "notify"

        fun enqueue(context: Context, notifyWhenNothingToDo: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<LogbookSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .setInputData(workDataOf(KEY_NOTIFY to notifyWhenNothingToDo))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
