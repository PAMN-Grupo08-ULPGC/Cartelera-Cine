package es.ulpgc.pamn.carteleracine.ui.register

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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class RegisterViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val sessionStore = InMemorySessionStore()
    private val viewModel = RegisterViewModel(AuthRepository(api, sessionStore))

    private fun fillAndSubmit(name: String = "Ana", email: String = "ana@correo.com", password: String = "secreta123") {
        viewModel.onNameChange(name)
        viewModel.onEmailChange(email)
        viewModel.onPasswordChange(password)
        viewModel.submit()
    }

    @Test fun `registro correcto guarda la sesion`() = runTest {
        api.onRegister = { sessionOf(Role.CUSTOMER) }
        fillAndSubmit()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isRegistered)
        assertEquals(sessionOf(Role.CUSTOMER), sessionStore.session.value)
    }

    @Test fun `datos no validos marcan cada campo y no envian nada`() = runTest {
        fillAndSubmit(name = "  ", email = "ana@correo", password = "1234567")
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(InputError.REQUIRED, state.nameError)
        assertEquals(InputError.INVALID_EMAIL, state.emailError)
        assertEquals(InputError.TOO_SHORT, state.passwordError)
        assertEquals(0, api.registerCalls)
    }

    @Test fun `correo ya registrado sale bajo el correo y se conserva lo escrito`() = runTest {
        api.onRegister = { throw problem(409, ProblemTypes.EMAIL_ALREADY_REGISTERED,
            """[{"field":"email","message":"Email is already registered"}]""") }
        fillAndSubmit()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(InputError.EMAIL_TAKEN, state.emailError)
        assertEquals("Ana", state.name)
        assertEquals("ana@correo.com", state.email)
    }

    @Test fun `un campo rechazado por el servidor sale bajo ese campo`() = runTest {
        api.onRegister = { throw problem(400, ProblemTypes.VALIDATION_FAILED,
            """[{"field":"name","message":"Name is too long"}]""") }
        fillAndSubmit()
        advanceUntilIdle()
        assertEquals(InputError.INVALID, viewModel.uiState.value.nameError)
        assertNull(viewModel.uiState.value.emailError)
    }

    @Test fun `sin red muestra el error de conexion`() = runTest {
        api.onRegister = { throw IOException("sin red") }
        fillAndSubmit()
        advanceUntilIdle()
        assertEquals(RegisterFormError.NETWORK, viewModel.uiState.value.formError)
    }

    @Test fun `la doble pulsacion solo envia una peticion`() = runTest {
        api.onRegister = { sessionOf(Role.CUSTOMER) }
        fillAndSubmit()
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(1, api.registerCalls)
    }
}
