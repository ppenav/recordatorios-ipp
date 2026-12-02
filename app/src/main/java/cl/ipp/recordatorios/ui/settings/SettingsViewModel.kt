package cl.ipp.recordatorios.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.ipp.recordatorios.BuildConfig
import cl.ipp.recordatorios.RecordatoriosApplication
import cl.ipp.recordatorios.data.ReminderRepository
import cl.ipp.recordatorios.data.auth.AuthRepository
import cl.ipp.recordatorios.data.auth.SessionState
import cl.ipp.recordatorios.data.preferences.PreferencesRepository
import cl.ipp.recordatorios.data.preferences.SortOrder
import cl.ipp.recordatorios.data.preferences.ThemeMode
import cl.ipp.recordatorios.data.preferences.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccessTestState(
    val otherUid: String = "",
    val running: Boolean = false,
    val result: String? = null
)

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val authRepository: AuthRepository,
    private val reminderRepository: ReminderRepository
) : ViewModel() {

    val showAccessTest: Boolean = BuildConfig.ACCESS_TEST

    val account: StateFlow<SessionState.SignedIn?> = authRepository.session
        .map { it as? SessionState.SignedIn }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), authRepository.session.value as? SessionState.SignedIn)

    private val _accessTest = MutableStateFlow(AccessTestState())
    val accessTest: StateFlow<AccessTestState> = _accessTest.asStateFlow()

    fun signOut() {
        viewModelScope.launch {
            reminderRepository.clearLocalSession()
            authRepository.signOut()
        }
    }

    fun onOtherUidChange(uid: String) {
        _accessTest.value = _accessTest.value.copy(otherUid = uid.trim(), result = null)
    }

    fun runAccessTest() {
        val uid = _accessTest.value.otherUid
        if (uid.isEmpty()) return
        _accessTest.value = _accessTest.value.copy(running = true, result = null)
        viewModelScope.launch {
            val result = reminderRepository.tryReadAccount(uid)
            _accessTest.value = _accessTest.value.copy(running = false, result = result)
        }
    }

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    fun onThemeModeChange(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun onShowCompletedChange(show: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowCompleted(show) }
    }

    fun onSortOrderChange(order: SortOrder) {
        viewModelScope.launch { preferencesRepository.setSortOrder(order) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RecordatoriosApplication
                SettingsViewModel(
                    app.container.preferencesRepository,
                    app.container.authRepository,
                    app.container.reminderRepository
                )
            }
        }
    }
}
