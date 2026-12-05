package es.ulpgc.pamn.carteleracine.backend.errors

/** Un DTO que declara sus propios límites; RequestValidation lo comprueba al recibirlo (INF-05). */
interface Validatable {
    fun validate(): List<FieldError>
}

// texto@dominio.algo sin espacios ni caracteres de control: que el correo exista no se comprueba (spec 002, plan)
private val EMAIL_FORMAT = Regex("""^[^\s@\p{Cntrl}]+@[^\s@\p{Cntrl}]+\.[^\s@\p{Cntrl}]+$""")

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
}

fun fieldRules(block: FieldRules.() -> Unit): List<FieldError> = FieldRules().apply(block).errors
