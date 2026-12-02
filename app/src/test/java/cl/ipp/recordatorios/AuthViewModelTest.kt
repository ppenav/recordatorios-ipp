package cl.ipp.recordatorios

import cl.ipp.recordatorios.data.auth.SessionState
import cl.ipp.recordatorios.ui.auth.AuthMode
import cl.ipp.recordatorios.ui.auth.AuthViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val auth = FakeAuthRepository()

    private fun newViewModel() = AuthViewModel(auth) { it.contains("@") && it.contains(".") }

    @Test
    fun invalidDataDoesNotCallTheProvider() {
        val viewModel = newViewModel()
        viewModel.onEmailChange("pedro")
        viewModel.onPasswordChange("123")
        viewModel.submit()

        val state = viewModel.uiState.value
        assertNotNull(state.emailError)
        assertNotNull(state.passwordError)
        assertEquals(0, auth.calls)
    }

    @Test
    fun registerOpensSessionAndClearsPassword() {
        val viewModel = newViewModel()
        viewModel.onToggleMode()
        assertEquals(AuthMode.REGISTER, viewModel.uiState.value.mode)
        viewModel.onEmailChange("ana@correo.cl")
        viewModel.onPasswordChange("secreta1")
        viewModel.submit()

        assertTrue(auth.session.value is SessionState.SignedIn)
        assertEquals("", viewModel.uiState.value.password)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun wrongPasswordShowsErrorWithoutSession() {
        val viewModel = newViewModel()
        viewModel.onEmailChange("nadie@correo.cl")
        viewModel.onPasswordChange("secreta1")
        viewModel.submit()

        assertEquals("Correo o contraseña incorrectos.", viewModel.uiState.value.error)
        assertTrue(auth.session.value is SessionState.SignedOut)
    }

    @Test
    fun changingAFieldClearsThePreviousError() {
        val viewModel = newViewModel()
        viewModel.onEmailChange("nadie@correo.cl")
        viewModel.onPasswordChange("secreta1")
        viewModel.submit()
        viewModel.onPasswordChange("otra1234")

        assertNull(viewModel.uiState.value.error)
    }
}
