package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.UsersTable
import es.ulpgc.pamn.carteleracine.backend.auth.normalizeEmail
import es.ulpgc.pamn.carteleracine.backend.errors.FieldError
import es.ulpgc.pamn.carteleracine.backend.errors.FieldRules
import es.ulpgc.pamn.carteleracine.backend.errors.Validatable
import es.ulpgc.pamn.carteleracine.backend.errors.fieldRules
import kotlinx.serialization.Serializable

/** Las mismas reglas que el registro de clientes (spec 006, sección 2). Un valor nulo no se comprueba. */
private fun FieldRules.workerName(name: String?) {
    notBlank("name", name)
    noControlCharacters("name", name)
    maxLength("name", name, UsersTable.NAME_MAX_LENGTH)
}

private fun FieldRules.workerEmail(email: String?) {
    email("email", email)
    maxLength("email", email, UsersTable.EMAIL_MAX_LENGTH)
}

/** Cuerpo de POST /admin/workers (RF-16). */
@Serializable
data class CreateWorkerRequest(val name: String, val email: String) : Validatable {
    val trimmedName: String get() = name.trim()
    val normalizedEmail: String get() = normalizeEmail(email)

    override fun validate() = fieldRules {
        workerName(trimmedName)
        workerEmail(normalizedEmail)
    }

    override fun toString() = "CreateWorkerRequest(***)"   // sin datos personales (RNF-05)
}

/** Cuerpo de PATCH /admin/workers/{id}: solo cambian los campos enviados; `null` cuenta como no enviado. */
@Serializable
data class UpdateWorkerRequest(val name: String? = null, val email: String? = null, val isActive: Boolean? = null) :
    Validatable {
    val trimmedName: String? get() = name?.trim()
    val normalizedEmail: String? get() = email?.let(::normalizeEmail)

    override fun validate() = fieldRules {
        if (name == null && email == null && isActive == null) errors += FieldError("body", "Must contain at least one field")
        // La baja tiene su propia ruta (DELETE); aquí isActive solo sirve para reactivar (decisión 5)
        if (isActive == false) errors += FieldError("isActive", "Only true is allowed: use DELETE to deactivate")
        workerName(trimmedName)
        workerEmail(normalizedEmail)
    }

    override fun toString() = "UpdateWorkerRequest(***)"
}

/** Un trabajador tal como lo ve el panel: nunca la contraseña ni su hash. */
@Serializable
data class WorkerResponse(
    val id: String,
    val name: String,
    val email: String,
    val isActive: Boolean,
    val hasPassword: Boolean,   // false hasta que pone su primera contraseña
    val createdAt: String,      // ISO-8601 en UTC
)
