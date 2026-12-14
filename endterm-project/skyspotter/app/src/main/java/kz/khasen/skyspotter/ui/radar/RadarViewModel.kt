package kz.khasen.skyspotter.ui.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.khasen.skyspotter.data.auth.AuthRepository
import kz.khasen.skyspotter.data.prefs.SettingsRepository
import kz.khasen.skyspotter.data.repository.RadarMeta
import kz.khasen.skyspotter.data.repository.RadarRepository
import kz.khasen.skyspotter.data.repository.RefreshResult
import kz.khasen.skyspotter.model.Aircraft
import kz.khasen.skyspotter.model.RadarSettings
import kz.khasen.skyspotter.model.distanceKmTo

enum class RadarFilter(val label: String) { ALL("All"), AIRBORNE("Airborne"), GROUND("On ground"), NOTABLE("Notable") }
enum class RadarSort(val label: String) { DISTANCE("Nearest"), ALTITUDE("Highest"), SPEED("Fastest") }

data class RadarRow(val aircraft: Aircraft, val distanceKm: Double?)

data class RadarUiState(
    val rows: List<RadarRow> = emptyList(),
    val totalCount: Int = 0,
    val filter: RadarFilter = RadarFilter.ALL,
    val sort: RadarSort = RadarSort.DISTANCE,
    val query: String = "",
    val settings: RadarSettings = RadarSettings.Default,
    val meta: RadarMeta? = null,
    val isRefreshing: Boolean = false,
    val initialLoading: Boolean = true,
    val lastError: String? = null,
    val errorRetryable: Boolean = true
) {
    val isOffline: Boolean get() = meta != null && !meta.lastFetchOk
    val hasCache: Boolean get() = totalCount > 0
}

class RadarViewModel(
    private val repository: RadarRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val filter = MutableStateFlow(RadarFilter.ALL)
    private val sort = MutableStateFlow(RadarSort.DISTANCE)
    private val query = MutableStateFlow("")
    private val refreshing = MutableStateFlow(false)
    private val initialLoading = MutableStateFlow(true)
    private val error = MutableStateFlow<Pair<String, Boolean>?>(null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    private val controls = combine(filter, sort, query) { f, s, q -> Triple(f, s, q) }
    private val status = combine(refreshing, initialLoading, error) { r, l, e -> Triple(r, l, e) }

    val uiState: StateFlow<RadarUiState> = combine(
        repository.aircraft, repository.meta, settingsRepository.settings, controls, status
    ) { aircraft, meta, settings, (f, s, q), (r, l, e) ->
        val rows = aircraft
            .map { RadarRow(it, if (it.hasPosition) settings.center.distanceKmTo(it.latitude!!, it.longitude!!) else null) }
            .filter {
                when (f) {
                    RadarFilter.ALL -> true
                    RadarFilter.AIRBORNE -> !it.aircraft.onGround
                    RadarFilter.GROUND -> it.aircraft.onGround
                    RadarFilter.NOTABLE -> it.aircraft.category.notable || it.aircraft.isEmergency
                }
            }
            .filter { q.isBlank() || it.aircraft.displayName.contains(q, true) || it.aircraft.originCountry.contains(q, true) || it.aircraft.icao24.contains(q, true) }
            .let { list ->
                when (s) {
                    RadarSort.DISTANCE -> list.sortedWith(compareBy(nullsLast()) { it.distanceKm })
                    RadarSort.ALTITUDE -> list.sortedByDescending { it.aircraft.altitudeMeters ?: -1.0 }
                    RadarSort.SPEED -> list.sortedByDescending { it.aircraft.velocity ?: -1.0 }
                }
            }
        RadarUiState(
            rows = rows,
            totalCount = aircraft.size,
            filter = f,
            sort = s,
            query = q,
            settings = settings,
            meta = meta,
            isRefreshing = r,
            initialLoading = l && aircraft.isEmpty() && meta == null,
            lastError = e?.first,
            errorRetryable = e?.second ?: true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RadarUiState())

    val isSignedIn: Boolean get() = authRepository.currentUid != null

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.value = true
            when (val result = repository.refresh(force)) {
                is RefreshResult.Success -> {
                    error.value = null
                    if (force) _messages.emit("Radar updated · ${result.count} aircraft")
                }
                is RefreshResult.Failure -> error.value = result.message to result.retryable
            }
            refreshing.value = false
            initialLoading.value = false
        }
    }

    fun dismissError() {
        error.value = null
    }

    fun onFilterChange(value: RadarFilter) { filter.value = value }
    fun onSortChange(value: RadarSort) { sort.value = value }
    fun onQueryChange(value: String) { query.value = value }
}
