package es.ulpgc.pamn.carteleracine.backend.auth

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

/** Tabla password_reset_tokens de V1: solo guarda la huella SHA-256 del código, nunca el código (RF-15). */
object PasswordResetTokensTable : Table("password_reset_tokens") {
    private const val TOKEN_HASH_LENGTH = 64

    val tokenHash = char("token_hash", TOKEN_HASH_LENGTH)
    val userId = javaUUID("user_id").references(UsersTable.id)
    val createdAt = timestampWithTimeZone("created_at")
    val expiresAt = timestampWithTimeZone("expires_at")
    val usedAt = timestampWithTimeZone("used_at").nullable()   // nulo mientras no se ha usado
    override val primaryKey = PrimaryKey(tokenHash)
}
