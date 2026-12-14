package kz.khasen.skyspotter.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.khasen.skyspotter.data.auth.AuthRepository
import kz.khasen.skyspotter.data.auth.AuthState
import kz.khasen.skyspotter.data.prefs.SettingsRepository
import kz.khasen.skyspotter.data.repository.LogbookRepository
import kz.khasen.skyspotter.data.repository.RadarRepository
import kz.khasen.skyspotter.data.repository.WatchlistRepository
import kz.khasen.skyspotter.model.Aircraft
import kz.khasen.skyspotter.model.Sighting
import kz.khasen.skyspotter.model.WatchField
import kz.khasen.skyspotter.model.WatchItem
import kz.khasen.skyspotter.model.distanceKmTo
import kz.khasen.skyspotter.ui.navigation.Routes

sealed interface AircraftDetailUiState {
    data object Loading : AircraftDetailUiState
    data object Gone : AircraftDetailUiState
    data class Loaded(
        val aircraft: Aircraft,
        val distanceKm: Double?,
        val mySightings: List<Sighting>,
        val watchedBy: WatchItem?,
        val isSignedIn: Boolean
    ) : AircraftDetailUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AircraftDetailViewModel(
    radarRepository: RadarRepository,
    private val logbookRepository: LogbookRepository,
    private val watchlistRepository: WatchlistRepository,
    settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val icao24: String = checkNotNull(savedStateHandle[Routes.ARG_ICAO24])

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    private val userData = authRepository.authState.flatMapLatest { auth ->
        val uid = (auth as? AuthState.SignedIn)?.uid
        if (uid == null) flowOf(Triple<List<Sighting>, List<WatchItem>, Boolean>(emptyList(), emptyList(), false))
        else combine(logbookRepository.sightings(uid), watchlistRepository.items(uid)) { s, w -> Triple(s.filter { it.icao24 == icao24 }, w, true) }
    }

    val uiState: StateFlow<AircraftDetailUiState> = combine(
        radarRepository.aircraft(icao24), settingsRepository.settings, userData
    ) { aircraft, settings, (sightings, watchlist, signedIn) ->
        if (aircraft == null) AircraftDetailUiState.Gone
        else AircraftDetailUiState.Loaded(
            aircraft = aircraft,
            distanceKm = if (aircraft.hasPosition) settings.center.distanceKmTo(aircraft.latitude!!, aircraft.longitude!!) else null,
            mySightings = sightings,
            watchedBy = watchlist.firstOrNull { it.matches(aircraft) },
            isSignedIn = signedIn
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AircraftDetailUiState.Loading)

    fun logSighting(note: String) {
        val state = uiState.value as? AircraftDetailUiState.Loaded ?: return
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            logbookRepository.logSighting(uid, state.aircraft, state.distanceKm, note)
            _messages.emit("Logged ${state.aircraft.displayName} in your logbook")
        }
    }

    fun addToWatchlist() {
        val state = uiState.value as? AircraftDetailUiState.Loaded ?: return
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            val a = state.aircraft
            if (a.callsign != null) watchlistRepository.add(uid, a.displayName, "Callsign ${a.displayName}", WatchField.CALLSIGN)
            else watchlistRepository.add(uid, a.icao24, "Aircraft ${a.icao24.uppercase()}", WatchField.ICAO24)
            _messages.emit("Added to your watchlist — you'll be notified when it returns")
        }
    }
}
