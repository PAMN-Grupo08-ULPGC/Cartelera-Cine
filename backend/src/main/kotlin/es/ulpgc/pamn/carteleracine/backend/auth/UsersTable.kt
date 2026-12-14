package es.ulpgc.pamn.carteleracine.backend.auth

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

/** Tabla users de V1: la crea Flyway; Exposed solo la describe para consultarla. */
object UsersTable : Table("users") {
    const val NAME_MAX_LENGTH = 100
    const val EMAIL_MAX_LENGTH = 254
    private const val ROLE_MAX_LENGTH = 20

    val id = javaUUID("id")
    val name = varchar("name", NAME_MAX_LENGTH)
    val email = varchar("email", EMAIL_MAX_LENGTH)
    val passwordHash = text("password_hash").nullable()   // nulo hasta que el trabajador elige contraseña
    val role = enumerationByName<Role>("role", ROLE_MAX_LENGTH)
    val isActive = bool("is_active")
    val createdAt = timestampWithTimeZone("created_at")
    val updatedAt = timestampWithTimeZone("updated_at")
    override val primaryKey = PrimaryKey(id)
}
