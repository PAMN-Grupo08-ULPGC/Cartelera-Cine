package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.util.UUID

/** Cuenta tal como la ven las rutas: sin contraseña. */
data class User(val id: UUID, val name: String, val email: String, val role: Role) {
    fun toResponse() = UserResponse(id.toString(), name, email, role)
}

/** Lo que necesita el inicio de sesión. Lleva el hash, así que no sale del paquete auth. */
data class UserCredentials(val user: User, val passwordHash: String?, val isActive: Boolean)

class UserRepository(private val database: Database) {

    /**
     * Inserta un cliente dentro de una transacción ya abierta (el registro crea cuenta y sesión juntas).
     * ON CONFLICT DO NOTHING: con el correo repetido devuelve null, también si llegan dos registros a la vez (escenario 11).
     */
    fun insertCustomer(name: String, email: String, passwordHash: String): User? {
        val id = UUID.randomUUID()
        val insertedRows = UsersTable.insertIgnore {
            it[UsersTable.id] = id
            it[UsersTable.name] = name
            it[UsersTable.email] = email
            it[UsersTable.passwordHash] = passwordHash
            it[role] = Role.CUSTOMER
        }.insertedCount
        return if (insertedRows == 1) User(id, name, email, Role.CUSTOMER) else null
    }

    suspend fun findCredentialsByEmail(email: String): UserCredentials? = database.dbQuery {
        UsersTable.selectAll().where { UsersTable.email eq email }.singleOrNull()
            ?.let { UserCredentials(it.toUser(), it[UsersTable.passwordHash], it[UsersTable.isActive]) }
    }

    /**
     * Dentro de la transacción que crea la sesión: la cuenta sigue activa y con la contraseña que se verificó.
     * FOR SHARE choca con el UPDATE de un cambio de contraseña o de una baja: si llegan antes, se espera y se vuelve a
     * mirar la fila ya cambiada; si llegan después, esperan a que la sesión exista y la borran. Ninguna sesión abierta
     * con la contraseña anterior sobrevive al cambio (spec 005, observación N1 de la validación).
     */
    fun lockIfCredentialsUnchanged(userId: UUID, passwordHash: String): Boolean =
        UsersTable.select(UsersTable.id)
            .where { (UsersTable.id eq userId) and (UsersTable.passwordHash eq passwordHash) and UsersTable.isActive }
            .forUpdate(ForUpdateOption.PostgreSQL.ForShare)
            .singleOrNull() != null

    suspend fun findById(id: UUID): User? = database.dbQuery {
        UsersTable.selectAll().where { UsersTable.id eq id }.singleOrNull()?.toUser()
    }

    private fun ResultRow.toUser() =
        User(this[UsersTable.id], this[UsersTable.name], this[UsersTable.email], this[UsersTable.role])
}
