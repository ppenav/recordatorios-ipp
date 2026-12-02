package cl.ipp.recordatorios.data.auth

import kotlinx.coroutines.flow.StateFlow

sealed interface SessionState {
    data object Loading : SessionState
    data class SignedOut(val reason: String? = null) : SessionState
    data class SignedIn(val uid: String, val email: String) : SessionState
}

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val message: String) : AuthResult
}

interface AuthRepository {
    val session: StateFlow<SessionState>
    suspend fun signIn(email: String, password: String): AuthResult
    suspend fun register(email: String, password: String): AuthResult
    suspend fun verifySession()
    fun invalidateSession()
    fun signOut()
}
