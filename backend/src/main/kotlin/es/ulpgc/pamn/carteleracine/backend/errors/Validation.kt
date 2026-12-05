package es.ulpgc.pamn.carteleracine.backend.errors

import java.util.UUID

/** Un DTO que declara sus propios límites; RequestValidation lo comprueba al recibirlo (INF-05). */
interface Validatable {
    fun validate(): List<FieldError>
}

// texto@dominio.algo sin espacios ni caracteres de control: que el correo exista no se comprueba (spec 002, plan)
private val EMAIL_FORMAT = Regex("""^[^\s@\p{Cntrl}]+@[^\s@\p{Cntrl}]+\.[^\s@\p{Cntrl}]+$""")

// Forma canónica 8-4-4-4-12 en hexadecimal: UUID.fromString acepta también "1-1-1-1-1"
private val UUID_FORMAT = Regex("""^[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$""")

/** Reglas de límites para usar dentro de validate(): `fieldRules { maxLength("name", name, MAX_NAME) }`. */
class FieldRules {
    val errors = mutableListOf<FieldError>()

    fun maxLength(field: String, value: String?, max: Int) {
        if (value != null && value.length > max) errors += FieldError(field, "Must be at most $max characters")
    }

    fun minimum(field: String, value: Int?, min: Int) {
        if (value != null && value < min) errors += FieldError(field, "Must be at least $min")
    }

    fun minLength(field: String, value: String?, min: Int) {
        if (value != null && value.length < min) errors += FieldError(field, "Must be at least $min characters")
    }

    fun notBlank(field: String, value: String?) {
        if (value != null && value.isBlank()) errors += FieldError(field, "Must not be blank")
    }

    /** PostgreSQL no admite el carácter nulo en un texto: sin esta regla, un nombre con ese carácter daría 500. */
    fun noControlCharacters(field: String, value: String?) {
        if (value != null && value.any(Char::isISOControl)) errors += FieldError(field, "Must not contain control characters")
    }

    fun email(field: String, value: String?) {
        if (value != null && !EMAIL_FORMAT.matches(value)) errors += FieldError(field, "Must be a valid email address")
    }

    fun uuid(field: String, value: String?) {
        if (value != null && !UUID_FORMAT.matches(value)) errors += FieldError(field, "Must be a valid UUID")
    }

    fun itemCount(field: String, value: List<*>?, min: Int, max: Int) {
        if (value != null && value.size !in min..max) errors += FieldError(field, "Must have between $min and $max items")
    }

    fun noDuplicates(field: String, value: List<*>?) {
        if (value != null && value.toSet().size != value.size) errors += FieldError(field, "Must not contain duplicates")
    }
}

fun fieldRules(block: FieldRules.() -> Unit): List<FieldError> = FieldRules().apply(block).errors

/** El id de una ruta como UUID, o null si no tiene la forma canónica (entonces la ruta responde 404). */
fun parseUuid(text: String): UUID? = if (UUID_FORMAT.matches(text)) UUID.fromString(text) else null
