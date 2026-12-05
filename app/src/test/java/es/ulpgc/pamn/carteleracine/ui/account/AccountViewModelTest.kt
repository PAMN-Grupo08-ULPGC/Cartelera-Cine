package es.ulpgc.pamn.carteleracine.ui.account

import es.ulpgc.pamn.carteleracine.data.auth.AuthRepository
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.sessionOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class AccountViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val sessionStore = InMemorySessionStore()
    private val viewModel = AccountViewModel(AuthRepository(api, sessionStore))

    @Before fun startWithSession() = sessionStore.save(sessionOf(Role.CUSTOMER))

    @Test fun `cerrar sesion con red la borra y avisa`() = runTest {
        viewModel.logout()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLoggedOut)
        assertNull(sessionStore.session.value)
        assertEquals(1, api.logoutAuthorizations.size)
    }

    @Test fun `cerrar sesion sin red la borra igualmente`() = runTest {
        api.onLogout = { throw IOException("sin red") }
        viewModel.logout()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLoggedOut)
        assertNull(sessionStore.session.value)
    }

    @Test fun `la doble pulsacion solo cierra una vez`() = runTest {
        viewModel.logout()
        viewModel.logout()
        advanceUntilIdle()
        assertEquals(1, api.logoutAuthorizations.size)
    }
}
