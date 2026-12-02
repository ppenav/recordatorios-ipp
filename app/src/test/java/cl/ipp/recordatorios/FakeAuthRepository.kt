package cl.ipp.recordatorios

import cl.ipp.recordatorios.data.auth.AuthRepository
import cl.ipp.recordatorios.data.auth.AuthResult
import cl.ipp.recordatorios.data.auth.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeAuthRepository : AuthRepository {

    private val accounts = mutableMapOf<String, String>()
    private val _session = MutableStateFlow<SessionState>(SessionState.SignedOut())
    override val session: StateFlow<SessionState> = _session
    var calls = 0

    override suspend fun signIn(email: String, password: String): AuthResult {
        calls++
        if (accounts[email] != password) return AuthResult.Failure("Correo o contraseña incorrectos.")
        _session.value = SessionState.SignedIn(uid = "uid-$email", email = email)
        return AuthResult.Success
    }

    override suspend fun register(email: String, password: String): AuthResult {
        calls++
        if (email in accounts) return AuthResult.Failure("Ya existe una cuenta con ese correo.")
        accounts[email] = password
        _session.value = SessionState.SignedIn(uid = "uid-$email", email = email)
        return AuthResult.Success
    }

    override suspend fun verifySession() = Unit

    override fun invalidateSession() {
        _session.value = SessionState.SignedOut("Tu sesión ya no es válida. Ingresa nuevamente.")
    }

    override fun signOut() {
        _session.value = SessionState.SignedOut()
    }
}
