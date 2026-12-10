package es.ulpgc.pamn.carteleracine.data.remote

import es.ulpgc.pamn.carteleracine.data.remote.dto.FieldError
import es.ulpgc.pamn.carteleracine.data.remote.dto.ProblemDetail
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

/** El mismo JSON para toda la app: ignora campos nuevos del backend para no romperse si el contrato crece. */
val ApiJson = Json { ignoreUnknownKeys = true }

/** Lo que puede salir mal al llamar al backend, sin detalles de HTTP. */
sealed interface ApiError {
    data object Network : ApiError
    data class Problem(
        val type: String,
        val fieldErrors: List<FieldError> = emptyList(),
        val firstUsedAt: String? = null,
        val showtimeStartsAt: String? = null,
    ) : ApiError
    data object Unexpected : ApiError
}

/** Los `type` de ProblemDetail que la app trata de forma especial. */
object ProblemTypes {
    const val VALIDATION_FAILED = "/problems/validation-failed"
    const val INVALID_CREDENTIALS = "/problems/invalid-credentials"
    const val EMAIL_ALREADY_REGISTERED = "/problems/email-already-registered"
    const val UNAUTHENTICATED = "/problems/unauthenticated"
    const val NOT_FOUND = "/problems/not-found"
    const val SEATS_UNAVAILABLE = "/problems/seats-unavailable"
    const val SHOWTIME_CLOSED = "/problems/showtime-closed"
    const val BOOKING_EXPIRED = "/problems/booking-expired"
    const val BOOKING_ALREADY_PAID = "/problems/booking-already-paid"
    const val RESET_LINK_INVALID = "/problems/reset-link-invalid"
    const val TICKET_ALREADY_USED = "/problems/ticket-already-used"
    const val TICKET_OUTSIDE_TIME_WINDOW = "/problems/ticket-outside-time-window"
    const val TICKET_INVALID = "/problems/ticket-invalid"
}

fun Throwable.toApiError(): ApiError = when (this) {
    is IOException -> ApiError.Network
    is HttpException -> problemDetailOrNull()?.let {
        ApiError.Problem(it.type, it.errors.orEmpty(), it.firstUsedAt, it.showtimeStartsAt)
    } ?: ApiError.Unexpected
    else -> ApiError.Unexpected
}

private fun HttpException.problemDetailOrNull(): ProblemDetail? {
    val body = response()?.errorBody()?.string() ?: return null
    return runCatching { ApiJson.decodeFromString<ProblemDetail>(body) }.getOrNull()
}

/** El servidor rechazó [field] por no ser válido (400 validation-failed con errores por campo). */
fun ApiError.isInvalidField(field: String) = this is ApiError.Problem &&
    type == ProblemTypes.VALIDATION_FAILED && fieldErrors.any { it.field == field }
