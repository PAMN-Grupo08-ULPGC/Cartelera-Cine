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
