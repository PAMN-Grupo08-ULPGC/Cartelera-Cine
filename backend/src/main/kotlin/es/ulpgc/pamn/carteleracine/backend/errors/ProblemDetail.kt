package es.ulpgc.pamn.carteleracine.backend.errors

import kotlinx.serialization.Serializable

@Serializable
data class FieldError(val field: String, val message: String)

/** Cuerpo de error RFC 7807 (constitución §5). Los campos nulos no se envían. */
@Serializable
data class ProblemDetail(
    val type: String,
    val title: String,
    val status: Int,
    val detail: String? = null,
    val instance: String? = null,
    val errors: List<FieldError>? = null,
    val firstUsedAt: String? = null,       // solo en ticket-already-used (HU-09)
    val showtimeStartsAt: String? = null,  // solo en ticket-outside-time-window (HU-09)
)

/** Los `type` comunes del contrato. Los de negocio los añade cada HU junto a su excepción. */
object ProblemTypes {
    const val VALIDATION_FAILED = "/problems/validation-failed"
    const val UNAUTHENTICATED = "/problems/unauthenticated"
    const val FORBIDDEN = "/problems/forbidden"
    const val NOT_FOUND = "/problems/not-found"
    const val METHOD_NOT_ALLOWED = "/problems/method-not-allowed"
    const val INTERNAL_ERROR = "/problems/internal-error"
    const val SERVICE_UNAVAILABLE = "/problems/service-unavailable"
}
