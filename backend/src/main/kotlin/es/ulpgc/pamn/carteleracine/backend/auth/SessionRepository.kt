package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import java.util.UUID

/** El usuario autenticado de una petición: lo que necesitan saber las rutas. */
data class UserPrincipal(val userId: UUID, val role: Role)

/** Sesiones de usuario (INF-06). La hora sale del Clock, así los tests controlan la caducidad (INF-11). */
class SessionRepository(private val database: Database, private val clock: Clock) {

    /** Crea una sesión de 30 días y devuelve el token en claro: es la única vez que sale del servidor. */
    suspend fun create(userId: UUID): String {
        val token = SessionTokens.generate()
        val now = clock.instant()
        database.dbQuery {
            SessionsTable.insert {
                it[tokenHash] = SessionTokens.fingerprintOf(token)
                it[SessionsTable.userId] = userId
                it[createdAt] = now.atOffset(ZoneOffset.UTC)
                it[expiresAt] = now.plus(SESSION_DURATION).atOffset(ZoneOffset.UTC)
            }
        }
        return token
    }

    /** El dueño del token, solo si la sesión no ha caducado y la cuenta está activa; si no, null. */
    suspend fun findUserByToken(token: String): UserPrincipal? {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        return database.dbQuery {
            (SessionsTable innerJoin UsersTable)
                .select(UsersTable.id, UsersTable.role)
                .where {
                    (SessionsTable.tokenHash eq SessionTokens.fingerprintOf(token)) and
                        (SessionsTable.expiresAt greater now) and UsersTable.isActive
                }
                .singleOrNull()
                ?.let { UserPrincipal(it[UsersTable.id], it[UsersTable.role]) }
        }
    }

    private companion object {
        val SESSION_DURATION: Duration = Duration.ofDays(30)
    }
}
