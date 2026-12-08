package es.ulpgc.pamn.carteleracine.data.auth

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.problem
import es.ulpgc.pamn.carteleracine.support.sessionOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class AuthRepositoryTest {
    private val api = FakeApiService()
    private val sessionStore = InMemorySessionStore()
    private val repository = AuthRepository(api, sessionStore)

    @Test fun `login de un cliente guarda la sesion`() = runTest {
        api.onLogin = { sessionOf(Role.CUSTOMER) }
        val result = repository.login("ana@correo.com", "secreta123")
        assertEquals(AuthResult.LoggedIn(sessionOf(Role.CUSTOMER).user), result)
        assertEquals(sessionOf(Role.CUSTOMER), sessionStore.session.value)
    }

    @Test fun `login de un ADMIN no guarda la sesion y la cierra en el servidor`() = runTest {
        api.onLogin = { sessionOf(Role.ADMIN) }
        assertEquals(AuthResult.AdminAccount, repository.login("admin@correo.com", "secreta123"))
        assertNull(sessionStore.session.value)
        assertEquals(listOf<String?>("Bearer token-ADMIN"), api.logoutAuthorizations)
    }

    @Test fun `credenciales incorrectas devuelven el error sin guardar sesion`() = runTest {
        api.onLogin = { throw problem(401, ProblemTypes.INVALID_CREDENTIALS) }
        val result = repository.login("ana@correo.com", "mala")
        assertEquals(AuthResult.Failed(ApiError.Problem(ProblemTypes.INVALID_CREDENTIALS)), result)
        assertNull(sessionStore.session.value)
    }

    @Test fun `cerrar sesion avisa al servidor y borra la sesion`() = runTest {
        sessionStore.save(sessionOf(Role.CUSTOMER))
        repository.logout()
        assertEquals(1, api.logoutAuthorizations.size)
        assertNull(sessionStore.session.value)
    }

    @Test fun `cerrar sesion sin red borra la sesion igualmente`() = runTest {
        sessionStore.save(sessionOf(Role.CUSTOMER))
        api.onLogout = { throw IOException("sin red") }
        repository.logout()
        assertNull(sessionStore.session.value)
    }

    @Test fun `cerrar sesion con un token que el servidor no reconoce la borra igualmente`() = runTest {
        sessionStore.save(sessionOf(Role.CUSTOMER))
        api.onLogout = { throw problem(401, "/problems/unauthenticated") }
        repository.logout()
        assertNull(sessionStore.session.value)
    }
}
