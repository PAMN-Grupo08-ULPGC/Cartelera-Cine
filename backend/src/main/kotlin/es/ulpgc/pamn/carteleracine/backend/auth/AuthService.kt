package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.Database

/** Lógica de registro e inicio de sesión: las rutas solo reciben y responden. */
class AuthService(
    private val database: Database,
    private val users: UserRepository,
    private val sessions: SessionRepository,
) {
    /** RF-01: cuenta de cliente y sesión en la misma transacción; o las dos, o ninguna. */
    suspend fun register(request: RegisterRequest): AuthSession {
        // Argon2id es trabajo de CPU: se calcula antes, sin tener una conexión del pool ocupada
        val passwordHash = withContext(Dispatchers.Default) { PasswordHasher.hash(request.password) }
        return database.dbQuery {
            val user = users.insertCustomer(request.trimmedName, request.normalizedEmail, passwordHash)
                ?: throw EmailAlreadyRegisteredException()
            AuthSession(sessions.insertSession(user.id), user.toResponse())
        }
    }
}
