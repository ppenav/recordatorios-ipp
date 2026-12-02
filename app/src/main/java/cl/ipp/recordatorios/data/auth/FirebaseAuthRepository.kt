package cl.ipp.recordatorios.data.auth

import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val marker: SharedPreferences
) : AuthRepository {

    private val _session = MutableStateFlow<SessionState>(SessionState.Loading)
    override val session: StateFlow<SessionState> = _session.asStateFlow()

    @Volatile
    private var signOutRequested = false

    init {
        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            val hadSession = marker.getBoolean(KEY_HAD_SESSION, false)
            _session.value = when {
                user != null -> user.toSession()
                hadSession && !signOutRequested -> SessionState.SignedOut(SESSION_LOST)
                else -> SessionState.SignedOut()
            }
            marker.edit { putBoolean(KEY_HAD_SESSION, user != null) }
            signOutRequested = false
        }
    }

    override suspend fun signIn(email: String, password: String): AuthResult = attempt {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    override suspend fun register(email: String, password: String): AuthResult = attempt {
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
    }

    override suspend fun verifySession() {
        val user = auth.currentUser ?: return
        try {
            user.reload().await()
        } catch (e: FirebaseAuthInvalidUserException) {
            invalidateSession()
        } catch (e: FirebaseNetworkException) {
            return
        }
    }

    override fun invalidateSession() {
        if (auth.currentUser == null) {
            _session.value = SessionState.SignedOut(SESSION_LOST)
            return
        }
        auth.signOut()
    }

    override fun signOut() {
        signOutRequested = true
        auth.signOut()
    }

    private suspend fun attempt(block: suspend () -> Unit): AuthResult =
        try {
            block()
            AuthResult.Success
        } catch (e: Exception) {
            AuthResult.Failure(e.toMessage())
        }

    private fun Exception.toMessage(): String = when (this) {
        is FirebaseAuthWeakPasswordException -> "La contraseña debe tener al menos 6 caracteres."
        is FirebaseAuthUserCollisionException -> "Ya existe una cuenta con ese correo."
        is FirebaseAuthInvalidUserException -> "La cuenta no existe o fue deshabilitada."
        is FirebaseAuthInvalidCredentialsException -> "Correo o contraseña incorrectos."
        is FirebaseTooManyRequestsException -> "Demasiados intentos. Espera un momento y vuelve a intentar."
        is FirebaseNetworkException -> "Sin conexión. Revisa tu red e intenta de nuevo."
        else -> "No se pudo completar el acceso. Intenta nuevamente."
    }

    private fun FirebaseUser.toSession() = SessionState.SignedIn(uid = uid, email = email.orEmpty())

    private companion object {
        const val SESSION_LOST = "Tu sesión ya no es válida. Ingresa nuevamente."
        const val KEY_HAD_SESSION = "had_session"
    }
}
