package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Clock
import java.time.Duration
import java.time.ZoneOffset
import java.util.UUID

/** El usuario autenticado de una petición. La huella identifica la sesión concreta, para cerrar solo esa (RF-03). */
data class UserPrincipal(val userId: UUID, val role: Role, val sessionFingerprint: String)

/** Sesiones de usuario (INF-06). La hora sale del Clock, así los tests controlan la caducidad (INF-11). */
class SessionRepository(private val database: Database, private val clock: Clock) {

    /** Crea una sesión de 30 días y devuelve el token en claro: es la única vez que sale del servidor. */
    suspend fun create(userId: UUID): String = database.dbQuery { insertSession(userId) }

    /** Igual que create, pero dentro de una transacción ya abierta (el registro crea cuenta y sesión juntas). */
    fun insertSession(userId: UUID): String {
        val token = SessionTokens.generate()
        val now = clock.instant()
        SessionsTable.insert {
            it[tokenHash] = SessionTokens.fingerprintOf(token)
            it[SessionsTable.userId] = userId
            it[createdAt] = now.atOffset(ZoneOffset.UTC)
            it[expiresAt] = now.plus(SESSION_DURATION).atOffset(ZoneOffset.UTC)
        }
        return token
    }

    /** Borra solo la sesión con esta huella: las demás sesiones del usuario siguen (RF-03). */
    suspend fun delete(fingerprint: String) {
        database.dbQuery { SessionsTable.deleteWhere { tokenHash eq fingerprint } }
    }

    /** El dueño del token, solo si la sesión no ha caducado y la cuenta está activa; si no, null. */
    suspend fun findUserByToken(token: String): UserPrincipal? {
        val now = clock.instant().atOffset(ZoneOffset.UTC)
        val fingerprint = SessionTokens.fingerprintOf(token)        // se calcula una vez y sirve para las dos cosas
        return database.dbQuery {
            (SessionsTable innerJoin UsersTable)
                .select(UsersTable.id, UsersTable.role)
                .where {
                    (SessionsTable.tokenHash eq fingerprint) and
                        (SessionsTable.expiresAt greater now) and UsersTable.isActive
                }
                .singleOrNull()
                ?.let { UserPrincipal(it[UsersTable.id], it[UsersTable.role], fingerprint) }
        }
    }

    private companion object {
        val SESSION_DURATION: Duration = Duration.ofDays(30)
    }
}
