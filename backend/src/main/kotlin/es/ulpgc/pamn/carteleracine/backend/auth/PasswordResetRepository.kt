package es.ulpgc.pamn.carteleracine.backend.auth

import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** Un código sin usar: de quién es y hasta cuándo vale. */
data class UnusedCode(val userId: UUID, val expiresAt: Instant)

/** A quién va el correo de recuperación. */
data class ResetRecipient(val userId: UUID, val name: String, val email: String)

/** Códigos de recuperación (RF-15). Sus funciones se llaman dentro de una transacción ya abierta. */
class PasswordResetRepository {

    /** Cuenta activa con ese correo, de cualquier rol y tenga o no contraseña (decisión 3). */
    fun findActiveAccount(email: String): ResetRecipient? =
        UsersTable.select(UsersTable.id, UsersTable.name, UsersTable.email)
            .where { (UsersTable.email eq email) and UsersTable.isActive }
            .singleOrNull()
            ?.let { ResetRecipient(it[UsersTable.id], it[UsersTable.name], it[UsersTable.email]) }

    /** Solo sirve el último correo (decisión 2): borra los códigos sin usar de la cuenta y guarda la huella del nuevo. */
    fun replaceUnusedCodes(userId: UUID, codeFingerprint: String, now: Instant) {
        PasswordResetTokensTable.deleteWhere {
            (PasswordResetTokensTable.userId eq userId) and PasswordResetTokensTable.usedAt.isNull()
        }
        PasswordResetTokensTable.insert {
            it[tokenHash] = codeFingerprint
            it[PasswordResetTokensTable.userId] = userId
            it[createdAt] = now.atOffset(ZoneOffset.UTC)
            it[expiresAt] = now.plus(PASSWORD_RESET_VALIDITY).atOffset(ZoneOffset.UTC)
        }
    }

    /**
     * El código sin usar con esta huella, bloqueado hasta el final de la transacción: otra petición con el mismo
     * código espera aquí y, cuando esta confirma, ya lo ve usado (escenario 9). La caducidad la mira el servicio.
     */
    fun lockUnusedCode(codeFingerprint: String): UnusedCode? =
        PasswordResetTokensTable.select(PasswordResetTokensTable.userId, PasswordResetTokensTable.expiresAt)
            .where { (PasswordResetTokensTable.tokenHash eq codeFingerprint) and PasswordResetTokensTable.usedAt.isNull() }
            .forUpdate()
            .singleOrNull()
            ?.let { UnusedCode(it[PasswordResetTokensTable.userId], it[PasswordResetTokensTable.expiresAt].toInstant()) }

    fun markUsed(codeFingerprint: String, now: Instant) {
        PasswordResetTokensTable.update({ PasswordResetTokensTable.tokenHash eq codeFingerprint }) {
            it[usedAt] = now.atOffset(ZoneOffset.UTC)
        }
    }

    /** Cambia la contraseña solo si la cuenta sigue activa; false si está de baja (escenario 8). */
    fun changePassword(userId: UUID, passwordHash: String, now: Instant): Boolean =
        UsersTable.update({ (UsersTable.id eq userId) and UsersTable.isActive }) {
            it[UsersTable.passwordHash] = passwordHash
            it[updatedAt] = now.atOffset(ZoneOffset.UTC)
        } == 1

    /** Cambiar la contraseña cierra todas las sesiones de la cuenta, también la de quien la robó (ADR-021). */
    fun closeAllSessions(userId: UUID) {
        SessionsTable.deleteWhere { SessionsTable.userId eq userId }
    }
}
