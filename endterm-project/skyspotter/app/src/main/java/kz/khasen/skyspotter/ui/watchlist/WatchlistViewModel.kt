package kz.khasen.skyspotter.ui.watchlist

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
import kz.khasen.skyspotter.data.repository.RadarRepository
import kz.khasen.skyspotter.data.repository.WatchlistRepository
import kz.khasen.skyspotter.model.Aircraft
import kz.khasen.skyspotter.model.WatchField
import kz.khasen.skyspotter.model.WatchItem

data class WatchRow(val item: WatchItem, val liveMatches: List<Aircraft>)

data class WatchlistUiState(val rows: List<WatchRow> = emptyList(), val isLoading: Boolean = true)

data class WatchFormState(
    val id: Long? = null,
    val pattern: String = "",
    val label: String = "",
    val field: WatchField = WatchField.CALLSIGN,
    val notify: Boolean = true
) {
    val patternError: String? get() = when {
        pattern.isBlank() -> "Pattern is required"
        field == WatchField.ICAO24 && !(pattern.trim().length == 6 && pattern.trim().all { it.isLetterOrDigit() }) -> "ICAO24 is 6 hex characters, e.g. 3C6444"
        field == WatchField.CALLSIGN && pattern.trim().length < 2 -> "Use at least 2 characters"
        else -> null
    }
    val canSave: Boolean get() = patternError == null
}

@OptIn(ExperimentalCoroutinesApi::class)
class WatchlistViewModel(
    private val repository: WatchlistRepository,
    radarRepository: RadarRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    val uiState: StateFlow<WatchlistUiState> = authRepository.authState.flatMapLatest { auth ->
        val uid = (auth as? AuthState.SignedIn)?.uid ?: return@flatMapLatest flowOf(WatchlistUiState(isLoading = false))
        combine(repository.items(uid), radarRepository.aircraft) { items, aircraft ->
            WatchlistUiState(rows = items.map { item -> WatchRow(item, aircraft.filter { item.matches(it) }) }, isLoading = false)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WatchlistUiState())

    fun save(form: WatchFormState) {
        val uid = authRepository.currentUid ?: return
        if (!form.canSave) return
        viewModelScope.launch {
            if (form.id == null) {
                repository.add(uid, form.pattern, form.label, form.field)
                _messages.emit("Watching ${form.pattern.trim().uppercase()}")
            } else {
                repository.update(form.id, form.pattern, form.label, form.field, form.notify)
                _messages.emit("Watch item updated")
            }
        }
    }

    fun toggleNotify(item: WatchItem) {
        viewModelScope.launch { repository.setNotify(item.id, !item.notify) }
    }

    fun delete(item: WatchItem) {
        viewModelScope.launch {
            repository.delete(item.id)
            _messages.emit("Removed ${item.label.ifBlank { item.pattern }}")
        }
    }
}
