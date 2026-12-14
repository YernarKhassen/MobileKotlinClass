package kz.khasen.skyspotter.ui.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.khasen.skyspotter.data.auth.AuthRepository
import kz.khasen.skyspotter.data.auth.AuthResult
import kz.khasen.skyspotter.data.auth.AuthState
import kz.khasen.skyspotter.data.repository.LogbookRepository
import kz.khasen.skyspotter.model.UserProfile
import kz.khasen.skyspotter.work.LogbookSyncWorker

sealed interface ProfileUiState {
    data object Loading : ProfileUiState
    data object Guest : ProfileUiState
    data class Error(val message: String) : ProfileUiState
    data class Loaded(val profile: UserProfile, val localSightings: Int, val unsynced: Int, val isSaving: Boolean) : ProfileUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val appContext: Context,
    private val authRepository: AuthRepository,
    logbookRepository: LogbookRepository
) : ViewModel() {

    private val saving = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    val uiState: StateFlow<ProfileUiState> = authRepository.authState.flatMapLatest { auth ->
        when (auth) {
            AuthState.Loading -> flowOf(ProfileUiState.Loading)
            AuthState.Guest -> flowOf(ProfileUiState.Guest)
            is AuthState.SignedIn -> combine(
                authRepository.observeProfile(auth.uid), logbookRepository.count(auth.uid), logbookRepository.unsyncedCount(auth.uid), saving
            ) { result, count, unsynced, isSaving ->
                result.fold(
                    onSuccess = { profile ->
                        if (profile == null) ProfileUiState.Error("Profile not found in the cloud yet. Check your connection and retry.")
                        else ProfileUiState.Loaded(profile, count, unsynced, isSaving)
                    },
                    onFailure = { ProfileUiState.Error(it.message ?: "Could not load profile") }
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState.Loading)

    fun updateProfile(displayName: String, homeCity: String) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            saving.value = true
            when (val r = authRepository.updateProfile(uid, displayName, homeCity)) {
                AuthResult.Success -> _messages.emit("Profile updated")
                is AuthResult.Failure -> _messages.emit(r.message)
            }
            saving.value = false
        }
    }

    fun syncNow() {
        LogbookSyncWorker.enqueue(appContext, notifyWhenNothingToDo = true)
        viewModelScope.launch { _messages.emit("Sync scheduled") }
    }
}
