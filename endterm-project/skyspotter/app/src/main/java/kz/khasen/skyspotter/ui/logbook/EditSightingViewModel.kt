package kz.khasen.skyspotter.ui.logbook

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.khasen.skyspotter.data.repository.LogbookRepository
import kz.khasen.skyspotter.model.Sighting
import kz.khasen.skyspotter.ui.navigation.Routes

data class EditSightingUiState(
    val sighting: Sighting? = null,
    val callsign: String = "",
    val note: String = "",
    val loaded: Boolean = false,
    val saved: Boolean = false
) {
    val callsignError: String? get() = when {
        callsign.isNotEmpty() && callsign.isBlank() -> "Callsign cannot be blank"
        callsign.trim().length > 12 -> "Callsign is too long"
        callsign.isNotEmpty() && !callsign.trim().all { it.isLetterOrDigit() || it == '-' } -> "Only letters, digits and -"
        else -> null
    }
    val noteError: String? get() = if (note.length > 200) "Note is too long (max 200)" else null
    val canSave: Boolean get() = loaded && callsignError == null && noteError == null && callsign.isNotBlank()
}

class EditSightingViewModel(
    private val repository: LogbookRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val id: Long = checkNotNull(savedStateHandle[Routes.ARG_SIGHTING_ID])
    private val callsign = savedStateHandle.getStateFlow(KEY_CALLSIGN, "")
    private val note = savedStateHandle.getStateFlow(KEY_NOTE, "")
    private val saved = savedStateHandle.getStateFlow(KEY_SAVED, false)
    private val loaded = savedStateHandle.getStateFlow(KEY_LOADED, false)

    init {
        if (!savedStateHandle.contains(KEY_LOADED)) {
            viewModelScope.launch {
                repository.sighting(id).first()?.let {
                    savedStateHandle[KEY_CALLSIGN] = it.callsign
                    savedStateHandle[KEY_NOTE] = it.note
                }
                savedStateHandle[KEY_LOADED] = true
            }
        }
    }

    val uiState: StateFlow<EditSightingUiState> = combine(repository.sighting(id), callsign, note, saved, loaded) { s, c, n, sv, ld ->
        EditSightingUiState(sighting = s, callsign = c, note = n, loaded = ld, saved = sv)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditSightingUiState())

    fun onCallsignChange(v: String) { savedStateHandle[KEY_CALLSIGN] = v.uppercase() }
    fun onNoteChange(v: String) { savedStateHandle[KEY_NOTE] = v }

    fun save() {
        val s = uiState.value
        if (!s.canSave) return
        viewModelScope.launch {
            repository.updateNote(id, s.note, s.callsign)
            savedStateHandle[KEY_SAVED] = true
        }
    }

    private companion object {
        const val KEY_CALLSIGN = "callsign"
        const val KEY_NOTE = "note"
        const val KEY_SAVED = "saved"
        const val KEY_LOADED = "loaded"
    }
}
