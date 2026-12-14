package kz.khasen.skyspotter.ui.logbook

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.khasen.skyspotter.data.auth.AuthRepository
import kz.khasen.skyspotter.data.auth.AuthState
import kz.khasen.skyspotter.data.repository.LogbookRepository
import kz.khasen.skyspotter.model.AircraftCategory
import kz.khasen.skyspotter.model.Sighting
import kz.khasen.skyspotter.work.LogbookSyncWorker

data class LogbookStats(val total: Int, val countries: Int, val uniqueAircraft: Int, val favouriteCategory: AircraftCategory?)

data class LogbookUiState(
    val sightings: List<Sighting> = emptyList(),
    val stats: LogbookStats = LogbookStats(0, 0, 0, null),
    val unsynced: Int = 0,
    val isSyncing: Boolean = false,
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class LogbookViewModel(
    private val appContext: Context,
    private val repository: LogbookRepository,
    authRepository: AuthRepository
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    private val syncRunning = WorkManager.getInstance(appContext)
        .getWorkInfosForUniqueWorkFlow(LogbookSyncWorker.UNIQUE_NAME)
        .map { infos -> infos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED } }

    val uiState: StateFlow<LogbookUiState> = authRepository.authState.flatMapLatest { auth ->
        val uid = (auth as? AuthState.SignedIn)?.uid ?: return@flatMapLatest flowOf(LogbookUiState(isLoading = false))
        combine(repository.sightings(uid), repository.unsyncedCount(uid), syncRunning) { sightings, unsynced, syncing ->
            LogbookUiState(
                sightings = sightings,
                stats = LogbookStats(
                    total = sightings.size,
                    countries = sightings.map { it.originCountry }.distinct().size,
                    uniqueAircraft = sightings.map { it.icao24 }.distinct().size,
                    favouriteCategory = sightings.groupingBy { it.category }.eachCount().maxByOrNull { it.value }?.key
                ),
                unsynced = unsynced,
                isSyncing = syncing,
                isLoading = false
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogbookUiState())

    fun delete(sighting: Sighting) {
        viewModelScope.launch {
            repository.delete(sighting.id)
            _messages.emit("Deleted sighting of ${sighting.callsign}")
        }
    }

    fun syncNow() {
        LogbookSyncWorker.enqueue(appContext, notifyWhenNothingToDo = true)
        viewModelScope.launch { _messages.emit("Sync scheduled — runs as soon as you're online") }
    }
}
