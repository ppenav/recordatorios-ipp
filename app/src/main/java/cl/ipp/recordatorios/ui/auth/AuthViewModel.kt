package cl.ipp.recordatorios.ui.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.ipp.recordatorios.RecordatoriosApplication
import cl.ipp.recordatorios.data.auth.AuthRepository
import cl.ipp.recordatorios.data.auth.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode { SIGN_IN, REGISTER }

data class AuthUiState(
    val mode: AuthMode = AuthMode.SIGN_IN,
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

const val PASSWORD_MIN_LENGTH = 6

fun validateEmail(email: String, isValidFormat: (String) -> Boolean): String? =
    if (!isValidFormat(email.trim())) "Ingresa un correo válido" else null

fun validatePassword(password: String): String? =
    if (password.length < PASSWORD_MIN_LENGTH) "La contraseña debe tener al menos $PASSWORD_MIN_LENGTH caracteres" else null

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val isValidEmailFormat: (String) -> Boolean = { Patterns.EMAIL_ADDRESS.matcher(it).matches() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) = _uiState.update { it.copy(email = email, emailError = null, error = null) }

    fun onPasswordChange(password: String) = _uiState.update { it.copy(password = password, passwordError = null, error = null) }

    fun onToggleMode() = _uiState.update {
        it.copy(
            mode = if (it.mode == AuthMode.SIGN_IN) AuthMode.REGISTER else AuthMode.SIGN_IN,
            emailError = null,
            passwordError = null,
            error = null
        )
    }

    fun submit() {
        val state = _uiState.value
        if (state.isLoading) return
        val emailError = validateEmail(state.email, isValidEmailFormat)
        val passwordError = validatePassword(state.password)
        if (emailError != null || passwordError != null) {
            _uiState.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = if (state.mode == AuthMode.SIGN_IN) {
                authRepository.signIn(state.email, state.password)
            } else {
                authRepository.register(state.email, state.password)
            }
            _uiState.update {
                when (result) {
                    AuthResult.Success -> it.copy(isLoading = false, password = "")
                    is AuthResult.Failure -> it.copy(isLoading = false, error = result.message)
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RecordatoriosApplication
                AuthViewModel(app.container.authRepository)
            }
        }
    }
}
