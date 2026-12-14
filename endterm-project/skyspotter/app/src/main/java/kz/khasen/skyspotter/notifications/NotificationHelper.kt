package kz.khasen.skyspotter.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kz.khasen.skyspotter.MainActivity
import kz.khasen.skyspotter.R
import kz.khasen.skyspotter.work.RadarAlert

object NotificationHelper {
    const val CHANNEL_RADAR = "radar_alerts"
    const val CHANNEL_SYNC = "sync_status"
    const val EXTRA_ICAO24 = "icao24"
    private const val SYNC_NOTIFICATION_ID = 1_000

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_RADAR, "Radar alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Watchlist matches, heavy or unusual aircraft and emergency squawks near your city"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SYNC, "Logbook sync", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Background synchronisation of your logbook with the cloud"
            }
        )
    }

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun showRadarAlert(context: Context, alert: RadarAlert) {
        if (!hasPermission(context)) return
        val aircraft = alert.aircraft
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ICAO24, aircraft.icao24)
        }
        val pending = PendingIntent.getActivity(
            context, aircraft.icao24.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val altitude = aircraft.altitudeMeters?.let { " · ${it.toInt()} m" } ?: ""
        val notification = NotificationCompat.Builder(context, CHANNEL_RADAR)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("${aircraft.displayName} — ${alert.reason}")
            .setContentText("${aircraft.originCountry}$altitude · tap to open")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        NotificationManagerCompat.from(context).notify(aircraft.icao24.hashCode(), notification)
    }

    fun showSyncResult(context: Context, uploaded: Int, failed: Boolean) {
        if (!hasPermission(context)) return
        val text = when {
            failed -> "Logbook sync failed — will retry when online"
            uploaded == 0 -> "Logbook is up to date"
            else -> "Synced $uploaded sighting(s) to the cloud"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_SYNC)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Sky Spotter")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(SYNC_NOTIFICATION_ID, notification)
    }
}
