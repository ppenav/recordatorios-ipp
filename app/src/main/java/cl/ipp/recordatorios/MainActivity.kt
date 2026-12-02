package cl.ipp.recordatorios

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.ipp.recordatorios.data.auth.SessionState
import cl.ipp.recordatorios.data.preferences.UserPreferences
import cl.ipp.recordatorios.navigation.RecordatoriosNavHost
import cl.ipp.recordatorios.ui.auth.AuthScreen
import cl.ipp.recordatorios.ui.auth.AuthViewModel
import cl.ipp.recordatorios.ui.components.StatusMessage
import cl.ipp.recordatorios.ui.theme.RecordatoriosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as RecordatoriosApplication).container
        setContent {
            val preferences by container.preferencesRepository.preferences.collectAsStateWithLifecycle(UserPreferences())
            val session by container.authRepository.session.collectAsStateWithLifecycle()
            RecordatoriosTheme(themeMode = preferences.themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    when (val current = session) {
                        SessionState.Loading -> StatusMessage(message = "Verificando tu sesión...", loading = true)
                        is SessionState.SignedOut -> AuthScreen(
                            viewModel = viewModel(factory = AuthViewModel.Factory),
                            sessionMessage = current.reason
                        )
                        is SessionState.SignedIn -> key(current.uid) { RecordatoriosNavHost() }
                    }
                }
            }
        }
    }
}
