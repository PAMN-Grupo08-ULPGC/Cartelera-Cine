package es.ulpgc.pamn.carteleracine.ui.passwordreset

import es.ulpgc.pamn.carteleracine.data.auth.AuthRepository
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.PasswordReset
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class NewPasswordViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val viewModel = NewPasswordViewModel(AuthRepository(api, InMemorySessionStore()))

    private fun fillAndSubmit(
        code: String = "codigo", password: String = "nueva-clave", repeated: String = password,
    ) {
        viewModel.onCodeChange(code)
        viewModel.onPasswordChange(password)
        viewModel.onRepeatedPasswordChange(repeated)
        viewModel.submit()
    }

    @Test fun `con un codigo valido se cambia la contraseña`() = runTest {
        fillAndSubmit()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isChanged)
        assertEquals(listOf(PasswordReset("codigo", "nueva-clave")), api.passwordResets)
    }

    @Test fun `los espacios alrededor del codigo se ignoran`() = runTest {
        fillAndSubmit(code = "  codigo \n")
        advanceUntilIdle()
        assertEquals("codigo", api.passwordResets.single().token)
    }

    @Test fun `contraseñas distintas no envian nada`() = runTest {
        fillAndSubmit(repeated = "otra-clave")
        advanceUntilIdle()
        assertEquals(InputError.MISMATCH, viewModel.uiState.value.repeatedPasswordError)
        assertEquals(0, api.passwordResets.size)
    }

    @Test fun `una contraseña corta no envia nada`() = runTest {
        fillAndSubmit(password = "corta")
        advanceUntilIdle()
        assertEquals(InputError.TOO_SHORT, viewModel.uiState.value.passwordError)
        assertEquals(0, api.passwordResets.size)
    }

    @Test fun `sin codigo no se envia nada`() = runTest {
        fillAndSubmit(code = "   ")
        advanceUntilIdle()
        assertEquals(InputError.REQUIRED, viewModel.uiState.value.codeError)
        assertEquals(0, api.passwordResets.size)
    }

    @Test fun `un codigo caducado o usado se explica`() = runTest {
        val body = """{"type":"${ProblemTypes.RESET_LINK_INVALID}","title":"x","status":410}"""
        api.onResetPassword = { Response.error(410, body.toResponseBody()) }
        fillAndSubmit()
        advanceUntilIdle()
        assertEquals(NewPasswordError.INVALID_CODE, viewModel.uiState.value.formError)
    }

    @Test fun `sin red se conserva lo escrito`() = runTest {
        api.onResetPassword = { throw IOException("sin red") }
        fillAndSubmit()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(NewPasswordError.NETWORK, state.formError)
        assertEquals("codigo", state.code)
        assertEquals("nueva-clave", state.password)
    }

    @Test fun `la doble pulsacion solo envia una peticion`() = runTest {
        fillAndSubmit()
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(1, api.passwordResets.size)
    }

    @Test fun `al atender el cambio se vacia el formulario`() = runTest {
        fillAndSubmit()
        advanceUntilIdle()
        viewModel.onChangeHandled()
        assertEquals(NewPasswordUiState(), viewModel.uiState.value)
    }
}
