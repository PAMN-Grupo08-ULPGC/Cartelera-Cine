package es.ulpgc.pamn.carteleracine.data.validation

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidation
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidationRequest
import es.ulpgc.pamn.carteleracine.data.remote.toApiError
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Lo que la pantalla de escaneo recibe al validar un QR. */
sealed interface ValidationOutcome {
    data class Valid(val ticket: TicketValidation) : ValidationOutcome
    data class Rejected(val reason: RejectionReason) : ValidationOutcome
    data class Failed(val error: ValidationError) : ValidationOutcome
}

/** Motivos del contrato; la hora solo llega cuando el servidor la envía. */
sealed interface RejectionReason {
    data class AlreadyUsed(val firstUsedAt: String?) : RejectionReason
    data class OutsideTimeWindow(val showtimeStartsAt: String?) : RejectionReason
    data object InvalidQr : RejectionReason
    data object InvalidRequest : RejectionReason
}

enum class ValidationError { NETWORK, UNAUTHORIZED, FORBIDDEN, UNEXPECTED }

class TicketValidationRepository(private val api: ApiService) {
    suspend fun validate(qrCode: String): ValidationOutcome = try {
        ValidationOutcome.Valid(api.validateTicket(TicketValidationRequest(qrCode)))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        error.toOutcome()
    }
}

private fun Throwable.toOutcome(): ValidationOutcome = when (this) {
    is IOException -> ValidationOutcome.Failed(ValidationError.NETWORK)
    is HttpException -> when (code()) {
        401 -> ValidationOutcome.Failed(ValidationError.UNAUTHORIZED)
        403 -> ValidationOutcome.Failed(ValidationError.FORBIDDEN)
        400 -> ValidationOutcome.Rejected(RejectionReason.InvalidRequest)
        422 -> ValidationOutcome.Rejected(RejectionReason.InvalidQr)
        409 -> (toApiError() as? ApiError.Problem)?.toRejection()
            ?: ValidationOutcome.Failed(ValidationError.UNEXPECTED)
        else -> ValidationOutcome.Failed(ValidationError.UNEXPECTED)
    }
    else -> ValidationOutcome.Failed(ValidationError.UNEXPECTED)
}

private fun ApiError.Problem.toRejection(): ValidationOutcome.Rejected? = when (type) {
    ProblemTypes.TICKET_ALREADY_USED ->
        ValidationOutcome.Rejected(RejectionReason.AlreadyUsed(firstUsedAt))
    ProblemTypes.TICKET_OUTSIDE_TIME_WINDOW ->
        ValidationOutcome.Rejected(RejectionReason.OutsideTimeWindow(showtimeStartsAt))
    ProblemTypes.TICKET_INVALID -> ValidationOutcome.Rejected(RejectionReason.InvalidQr)
    else -> null
}
