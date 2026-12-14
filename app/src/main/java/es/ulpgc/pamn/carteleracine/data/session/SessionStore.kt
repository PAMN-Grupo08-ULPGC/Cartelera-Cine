package es.ulpgc.pamn.carteleracine.data.session

import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Sesión del usuario: `null` significa invitado. */
interface SessionStore {
    val session: StateFlow<AuthSession?>
    fun save(session: AuthSession)
    fun clear()
}

/**
 * Guarda la sesión solo en memoria, así que se pierde al cerrar la app.
 * Es provisional: el almacenamiento local de la app está por decidir en equipo,
 * y cuando se decida basta con otra implementación de [SessionStore].
 */
class InMemorySessionStore(
    private val onSessionCleared: () -> Unit = {},
) : SessionStore {
    private val currentSession = MutableStateFlow<AuthSession?>(null)
    override val session: StateFlow<AuthSession?> = currentSession.asStateFlow()

    override fun save(session: AuthSession) {
        currentSession.value = session
    }

    override fun clear() {
        currentSession.value = null
        onSessionCleared()
    }
}
