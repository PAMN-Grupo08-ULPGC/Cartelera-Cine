package es.ulpgc.pamn.carteleracine.backend.auth

import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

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
}
