package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.UsersTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** Una cuenta de trabajador sin la contraseña: solo se sabe si ya tiene una. */
data class Worker(
    val id: UUID, val name: String, val email: String, val isActive: Boolean, val hasPassword: Boolean,
    val createdAt: Instant,
) {
    fun toResponse() = WorkerResponse(id.toString(), name, email, isActive, hasPassword, createdAt.toString())
}

/**
 * Cuentas de trabajador (RF-16). Todas las consultas filtran role = WORKER: el administrador no ve ni toca clientes
 * ni administradores (decisión 6). Sus funciones se llaman dentro de una transacción ya abierta.
 */
class WorkerRepository {
    private val columns = listOf(
        UsersTable.id, UsersTable.name, UsersTable.email, UsersTable.isActive, UsersTable.passwordHash,
        UsersTable.createdAt,
    )

    /** ON CONFLICT DO NOTHING: con el correo ya usado devuelve null, también si llegan dos altas a la vez. */
    fun insertWorker(name: String, email: String, now: Instant): Worker? {
        val id = UUID.randomUUID()
        val insertedRows = UsersTable.insertIgnore {
            it[UsersTable.id] = id
            it[UsersTable.name] = name
            it[UsersTable.email] = email
            it[role] = Role.WORKER   // sin contraseña: la pone él con el código del correo
            it[isActive] = true
            it[createdAt] = now.atOffset(ZoneOffset.UTC)
            it[updatedAt] = now.atOffset(ZoneOffset.UTC)
        }.insertedCount
        return if (insertedRows == 1) Worker(id, name, email, isActive = true, hasPassword = false, createdAt = now) else null
    }

    /** Activos y dados de baja, por nombre; el correo desempata para que el orden sea estable. */
    fun findAll(): List<Worker> =
        UsersTable.select(columns).where { UsersTable.role eq Role.WORKER }
            .orderBy(UsersTable.name to SortOrder.ASC, UsersTable.email to SortOrder.ASC)
            .map { it.toWorker() }

    fun findById(id: UUID): Worker? =
        UsersTable.select(columns).where { (UsersTable.id eq id) and (UsersTable.role eq Role.WORKER) }
            .singleOrNull()?.toWorker()

    /**
     * La misma lectura, bloqueando la fila hasta el final de la transacción (`FOR NO KEY UPDATE`): una baja o un
     * cambio de contraseña a la vez esperan, y lo que se decide con ella sigue siendo cierto al confirmar.
     */
    fun lockById(id: UUID): Worker? =
        UsersTable.select(columns).where { (UsersTable.id eq id) and (UsersTable.role eq Role.WORKER) }
            .forUpdate(ForUpdateOption.PostgreSQL.ForNoKeyUpdate)
            .singleOrNull()?.toWorker()

    /** Cualquier otra cuenta, sea del rol que sea: el correo es único en toda la tabla. */
    fun isEmailTakenByOther(email: String, id: UUID): Boolean =
        UsersTable.select(UsersTable.id).where { (UsersTable.email eq email) and (UsersTable.id neq id) }.any()

    /** Solo los campos enviados; [reactivate] pone is_active = true. Llamar con la fila ya bloqueada (lockById). */
    fun update(id: UUID, name: String?, email: String?, reactivate: Boolean, now: Instant) {
        UsersTable.update({ (UsersTable.id eq id) and (UsersTable.role eq Role.WORKER) }) {
            name?.let { newName -> it[UsersTable.name] = newName }
            email?.let { newEmail -> it[UsersTable.email] = newEmail }
            if (reactivate) it[isActive] = true
            it[updatedAt] = now.atOffset(ZoneOffset.UTC)
        }
    }

    /** false si no es un trabajador. Si ya estaba de baja, la deja igual y devuelve true (DELETE idempotente). */
    fun deactivate(id: UUID, now: Instant): Boolean =
        UsersTable.update({ (UsersTable.id eq id) and (UsersTable.role eq Role.WORKER) }) {
            it[isActive] = false
            it[updatedAt] = now.atOffset(ZoneOffset.UTC)
        } == 1

    private fun ResultRow.toWorker() = Worker(
        this[UsersTable.id], this[UsersTable.name], this[UsersTable.email], this[UsersTable.isActive],
        hasPassword = this[UsersTable.passwordHash] != null, createdAt = this[UsersTable.createdAt].toInstant(),
    )
}
