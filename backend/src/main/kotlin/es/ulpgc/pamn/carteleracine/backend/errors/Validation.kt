package es.ulpgc.pamn.carteleracine.backend.errors

/** Un DTO que declara sus propios límites; RequestValidation lo comprueba al recibirlo (INF-05). */
interface Validatable {
    fun validate(): List<FieldError>
}

/** Reglas de límites para usar dentro de validate(): `fieldRules { maxLength("name", name, MAX_NAME) }`. */
class FieldRules {
    val errors = mutableListOf<FieldError>()

    fun maxLength(field: String, value: String?, max: Int) {
        if (value != null && value.length > max) errors += FieldError(field, "Must be at most $max characters")
    }

    fun minimum(field: String, value: Int?, min: Int) {
        if (value != null && value < min) errors += FieldError(field, "Must be at least $min")
    }
}

fun fieldRules(block: FieldRules.() -> Unit): List<FieldError> = FieldRules().apply(block).errors
