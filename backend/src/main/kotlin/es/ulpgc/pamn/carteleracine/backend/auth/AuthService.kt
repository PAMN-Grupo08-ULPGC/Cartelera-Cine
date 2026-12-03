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

    /**
     * RF-02: siempre se verifica una contraseña, exista o no la cuenta. Sin cuenta (o sin contraseña) se compara
     * con un hash ficticio, así que el tiempo de respuesta no revela qué correos están registrados (decisión 3).
     */
    suspend fun login(request: LoginRequest): AuthSession {
        val credentials = users.findCredentialsByEmail(normalizeEmail(request.email))
        val hashToCheck = credentials?.passwordHash ?: DUMMY_PASSWORD_HASH
        val passwordMatches = withContext(Dispatchers.Default) { PasswordHasher.verify(request.password, hashToCheck) }
        if (credentials?.passwordHash == null || !credentials.isActive || !passwordMatches) {
            throw InvalidCredentialsException()
        }
        return AuthSession(sessions.create(credentials.user.id), credentials.user.toResponse())
    }

    private companion object {
        // Mismos parámetros que un hash real; se calcula una vez, al crear el primer AuthService (al arrancar)
        val DUMMY_PASSWORD_HASH: String = PasswordHasher.hash(SessionTokens.generate())
    }
}
