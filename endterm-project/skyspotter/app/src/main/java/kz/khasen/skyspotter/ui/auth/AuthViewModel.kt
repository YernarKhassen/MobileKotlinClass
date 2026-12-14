package kz.khasen.skyspotter.ui.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.khasen.skyspotter.data.auth.AuthRepository
import kz.khasen.skyspotter.data.auth.AuthResult

data class AuthUiState(
    val isSignUp: Boolean = false,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val displayName: String = "",
    val homeCity: String = "Almaty",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val success: Boolean = false
) {
    val emailError: String? get() = if (email.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) "Enter a valid email" else null
    val passwordError: String? get() = if (password.isNotEmpty() && password.length < 6) "At least 6 characters" else null
    val confirmError: String? get() = if (isSignUp && confirmPassword.isNotEmpty() && confirmPassword != password) "Passwords do not match" else null
    val nameError: String? get() = if (isSignUp && displayName.isNotEmpty() && displayName.trim().length < 2) "Name is too short" else null
    val canSubmit: Boolean
        get() = !isSubmitting && email.isNotBlank() && password.isNotBlank() && emailError == null && passwordError == null &&
            (!isSignUp || (displayName.isNotBlank() && nameError == null && confirmPassword == password && homeCity.isNotBlank()))
}

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState

    fun setMode(signUp: Boolean) = _uiState.update { it.copy(isSignUp = signUp, error = null) }
    fun onEmail(v: String) = _uiState.update { it.copy(email = v, error = null) }
    fun onPassword(v: String) = _uiState.update { it.copy(password = v, error = null) }
    fun onConfirm(v: String) = _uiState.update { it.copy(confirmPassword = v, error = null) }
    fun onName(v: String) = _uiState.update { it.copy(displayName = v, error = null) }
    fun onCity(v: String) = _uiState.update { it.copy(homeCity = v, error = null) }

    fun submit() {
        val s = _uiState.value
        if (!s.canSubmit) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            val result = if (s.isSignUp) repository.signUp(s.email, s.password, s.displayName, s.homeCity) else repository.signIn(s.email, s.password)
            _uiState.update {
                when (result) {
                    AuthResult.Success -> it.copy(isSubmitting = false, success = true)
                    is AuthResult.Failure -> it.copy(isSubmitting = false, error = result.message)
                }
            }
        }
    }
}
