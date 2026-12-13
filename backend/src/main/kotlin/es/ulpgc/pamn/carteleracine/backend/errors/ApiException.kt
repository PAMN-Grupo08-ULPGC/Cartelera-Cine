package es.ulpgc.pamn.carteleracine.backend.errors

import io.ktor.http.HttpStatusCode

/**
 * Base de los errores de negocio (ADR-020). Cada HU la extiende, por ejemplo:
 * class SeatsUnavailableException : ApiException(HttpStatusCode.Conflict, "/problems/seats-unavailable", "...")
 */
open class ApiException(
    val status: HttpStatusCode,
    val type: String,
    val title: String,
    val errors: List<FieldError>? = null,
) : RuntimeException(title) {
    /** Las subclases lo sobrescriben si necesitan campos extra, como firstUsedAt. */
    open fun toProblemDetail(instance: String) =
        ProblemDetail(type = type, title = title, status = status.value, instance = instance, errors = errors)
}

/** No existe, o no es del usuario que lo pide: en ambos casos no se revela nada. */
class NotFoundException : ApiException(HttpStatusCode.NotFound, ProblemTypes.NOT_FOUND, "Resource not found")

/** Datos de la petición que no cumplen el contrato: 400 con los campos que fallan. */
class ValidationFailedException(errors: List<FieldError>) :
    ApiException(HttpStatusCode.BadRequest, ProblemTypes.VALIDATION_FAILED, "Invalid request", errors)
