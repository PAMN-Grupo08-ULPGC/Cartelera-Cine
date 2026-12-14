package es.ulpgc.pamn.carteleracine.ui.passwordreset

import es.ulpgc.pamn.carteleracine.data.auth.AuthRepository
import es.ulpgc.pamn.carteleracine.data.remote.dto.PasswordResetRequest
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class RequestResetViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val viewModel = RequestResetViewModel(AuthRepository(api, InMemorySessionStore()))

    private fun fillAndSubmit(email: String = "ana@correo.com") {
        viewModel.onEmailChange(email)
        viewModel.submit()
    }

    @Test fun `con un correo valido se avisa de que se ha enviado`() = runTest {
        fillAndSubmit(" ana@correo.com ")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSent)
        assertEquals(listOf(PasswordResetRequest("ana@correo.com")), api.resetRequests)
    }

    @Test fun `un correo mal escrito no envia nada`() = runTest {
        fillAndSubmit("ana@correo")
        advanceUntilIdle()
        assertEquals(InputError.INVALID_EMAIL, viewModel.uiState.value.emailError)
        assertEquals(0, api.resetRequests.size)
    }

    @Test fun `sin red se conserva lo escrito y se puede reintentar`() = runTest {
        api.onRequestReset = { throw IOException("sin red") }
        fillAndSubmit()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(RequestResetError.NETWORK, state.formError)
        assertEquals("ana@correo.com", state.email)
        assertEquals(false, state.isSubmitting)
    }

    @Test fun `la doble pulsacion solo envia una peticion`() = runTest {
        fillAndSubmit()
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(1, api.resetRequests.size)
    }
}
