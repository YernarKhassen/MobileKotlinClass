package kz.khasen.skyspotter

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kz.khasen.skyspotter.notifications.NotificationHelper
import kz.khasen.skyspotter.ui.navigation.AppNavigation
import kz.khasen.skyspotter.ui.theme.SkySpotterTheme

class MainActivity : ComponentActivity() {
    private var requestedAircraft by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedAircraft = intent?.getStringExtra(NotificationHelper.EXTRA_ICAO24)
        setContent {
            SkySpotterTheme {
                AppNavigation(initialAircraft = requestedAircraft)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestedAircraft = intent.getStringExtra(NotificationHelper.EXTRA_ICAO24)
    }
}
