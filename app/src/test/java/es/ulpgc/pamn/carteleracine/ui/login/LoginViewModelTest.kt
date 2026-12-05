package es.ulpgc.pamn.carteleracine.ui.login

import es.ulpgc.pamn.carteleracine.data.auth.AuthRepository
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.problem
import es.ulpgc.pamn.carteleracine.support.sessionOf
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class LoginViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val viewModel = LoginViewModel(AuthRepository(api, InMemorySessionStore()))

    private fun fillAndSubmit(email: String = "ana@correo.com", password: String = "secreta123") {
        viewModel.onEmailChange(email)
        viewModel.onPasswordChange(password)
        viewModel.submit()
    }

    @Test fun `un cliente entra con su rol`() = runTest {
        api.onLogin = { sessionOf(Role.CUSTOMER) }
        fillAndSubmit()
        advanceUntilIdle()
        assertEquals(Role.CUSTOMER, viewModel.uiState.value.loggedInRole)
        assertEquals(false, viewModel.uiState.value.isSubmitting)
    }

    @Test fun `un trabajador entra con su rol`() = runTest {
        api.onLogin = { sessionOf(Role.WORKER) }
        fillAndSubmit()
        advanceUntilIdle()
        assertEquals(Role.WORKER, viewModel.uiState.value.loggedInRole)
    }

    @Test fun `un administrador ve que debe usar el panel`() = runTest {
        api.onLogin = { sessionOf(Role.ADMIN) }
        fillAndSubmit()
        advanceUntilIdle()
        assertEquals(LoginFormError.ADMIN_ACCOUNT, viewModel.uiState.value.formError)
        assertNull(viewModel.uiState.value.loggedInRole)
    }

    @Test fun `credenciales incorrectas`() = runTest {
        api.onLogin = { throw problem(401, ProblemTypes.INVALID_CREDENTIALS) }
        fillAndSubmit()
        advanceUntilIdle()
        assertEquals(LoginFormError.INVALID_CREDENTIALS, viewModel.uiState.value.formError)
    }

    @Test fun `sin red se conserva lo escrito`() = runTest {
        api.onLogin = { throw IOException("sin red") }
        fillAndSubmit()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(LoginFormError.NETWORK, state.formError)
        assertEquals("ana@correo.com", state.email)
        assertEquals("secreta123", state.password)
    }

    @Test fun `campos vacios no envian nada`() = runTest {
        fillAndSubmit(email = "", password = "")
        advanceUntilIdle()
        assertEquals(InputError.REQUIRED, viewModel.uiState.value.emailError)
        assertEquals(InputError.REQUIRED, viewModel.uiState.value.passwordError)
        assertEquals(0, api.loginCalls)
    }

    @Test fun `la doble pulsacion solo envia una peticion`() = runTest {
        api.onLogin = { sessionOf(Role.CUSTOMER) }
        fillAndSubmit()
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(1, api.loginCalls)
    }

    @Test fun `onLoginHandled vacia el rol`() = runTest {
        api.onLogin = { sessionOf(Role.CUSTOMER) }
        fillAndSubmit()
        advanceUntilIdle()
        viewModel.onLoginHandled()
        assertNull(viewModel.uiState.value.loggedInRole)
    }
}
