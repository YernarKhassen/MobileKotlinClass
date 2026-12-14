package kz.khasen.skyspotter.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.khasen.skyspotter.data.prefs.SettingsRepository
import kz.khasen.skyspotter.data.repository.RadarRepository
import kz.khasen.skyspotter.data.repository.RefreshResult
import kz.khasen.skyspotter.model.GeoPoint
import kz.khasen.skyspotter.model.RadarSettings
import kz.khasen.skyspotter.work.RadarPollWorker

class SettingsViewModel(
    private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val radarRepository: RadarRepository
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    val settings: StateFlow<RadarSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RadarSettings.Default)

    fun selectPreset(name: String, center: GeoPoint) {
        viewModelScope.launch {
            settingsRepository.setLocation(name, center)
            reloadRadar("Radar area set to $name")
        }
    }

    fun setCustomLocation(name: String, lat: Double, lon: Double): Boolean {
        if (name.isBlank() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
        viewModelScope.launch {
            settingsRepository.setLocation(name.trim(), GeoPoint(lat, lon))
            reloadRadar("Radar area set to ${name.trim()}")
        }
        return true
    }

    fun setRadius(km: Double) {
        viewModelScope.launch {
            settingsRepository.setRadius(km)
            reloadRadar("Radius set to ${km.toInt()} km")
        }
    }

    fun setNotifyWatchlist(v: Boolean) { viewModelScope.launch { settingsRepository.setNotifyWatchlist(v) } }
    fun setNotifyNotable(v: Boolean) { viewModelScope.launch { settingsRepository.setNotifyNotable(v) } }

    fun setBackgroundPolling(v: Boolean) {
        viewModelScope.launch {
            settingsRepository.setBackgroundPolling(v)
            if (v) RadarPollWorker.schedule(appContext) else RadarPollWorker.cancel(appContext)
            _messages.emit(if (v) "Background radar checks every 15 min enabled" else "Background checks disabled")
        }
    }

    private suspend fun reloadRadar(message: String) {
        when (val r = radarRepository.refresh(force = true)) {
            is RefreshResult.Success -> _messages.emit("$message · ${r.count} aircraft")
            is RefreshResult.Failure -> _messages.emit("$message · ${r.message}")
        }
    }
}
