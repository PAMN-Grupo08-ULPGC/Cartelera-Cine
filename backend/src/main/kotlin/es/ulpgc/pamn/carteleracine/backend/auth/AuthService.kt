package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.errors.ApiException
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import io.ktor.http.HttpStatusCode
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
        val email = normalizeEmail(request.email)
        // Datos que ninguna cuenta puede tener: 401 sin consultar ni calcular el hash (el carácter nulo haría fallar a PostgreSQL)
        if (request.password.length > MAX_PASSWORD_LENGTH || email.any(Char::isISOControl)) {
            throw InvalidCredentialsException()
        }
        val credentials = users.findCredentialsByEmail(email)
        val storedHash = credentials?.passwordHash
        val passwordMatches =
            withContext(Dispatchers.Default) { PasswordHasher.verify(request.password, storedHash ?: DUMMY_PASSWORD_HASH) }
        if (storedHash == null || !credentials.isActive || !passwordMatches) {
            throw InvalidCredentialsException()
        }
        // La contraseña se verificó fuera de la transacción: antes de crear la sesión se comprueba que no ha cambiado
        val token = database.dbQuery {
            if (!users.lockIfCredentialsUnchanged(credentials.user.id, storedHash)) throw InvalidCredentialsException()
            sessions.insertSession(credentials.user.id)
        }
        return AuthSession(token, credentials.user.toResponse())
    }

    /** RF-03: borra solo la sesión de esta petición; las de otros dispositivos siguen. */
    suspend fun logout(principal: UserPrincipal) = sessions.delete(principal.sessionFingerprint)

    /** Perfil. Si la cuenta desapareció entre la autenticación y la consulta, 401 como cualquier sesión no válida. */
    suspend fun currentUser(principal: UserPrincipal): UserResponse =
        users.findById(principal.userId)?.toResponse()
            ?: throw ApiException(HttpStatusCode.Unauthorized, ProblemTypes.UNAUTHENTICATED, "Authentication required")

    private companion object {
        // Mismos parámetros que un hash real; se calcula una vez, al crear el primer AuthService (al arrancar)
        val DUMMY_PASSWORD_HASH: String = PasswordHasher.hash(SessionTokens.generate())
    }
}
