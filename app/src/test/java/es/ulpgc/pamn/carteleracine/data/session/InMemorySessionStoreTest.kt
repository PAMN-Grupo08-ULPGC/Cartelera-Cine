package es.ulpgc.pamn.carteleracine.data.session

import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.remote.dto.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InMemorySessionStoreTest {
    private val session = AuthSession(
        token = "token",
        user = User("u1", "Cliente", "cliente@test.invalid", Role.CUSTOMER),
    )

    @Test fun `al vaciar la sesión se avisa una vez`() {
        var cleared = 0
        val store = InMemorySessionStore(onSessionCleared = { cleared++ })
        store.save(session)
        store.clear()
        assertEquals(1, cleared)
        assertNull(store.session.value)
    }

    @Test fun `guardar no dispara el aviso`() {
        var cleared = 0
        val store = InMemorySessionStore(onSessionCleared = { cleared++ })
        store.save(session)
        assertEquals(0, cleared)
        assertEquals(session, store.session.value)
    }
}
