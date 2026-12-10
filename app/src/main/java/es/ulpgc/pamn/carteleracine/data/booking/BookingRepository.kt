package es.ulpgc.pamn.carteleracine.data.booking

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking
import es.ulpgc.pamn.carteleracine.data.remote.dto.CreateBookingRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatMap
import es.ulpgc.pamn.carteleracine.data.remote.toApiError
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import kotlin.coroutines.cancellation.CancellationException

/** Resultado de una llamada: el dato o el motivo del fallo, nunca una excepción hacia la interfaz. */
sealed interface BookingResult<out T> {
    data class Success<T>(val data: T) : BookingResult<T>
    data class Failed(val error: ApiError) : BookingResult<Nothing>
}

class BookingRepository(private val api: ApiService, private val sessionStore: SessionStore) {

    suspend fun seatMap(showtimeId: String): BookingResult<SeatMap> = call { api.getSeatMap(showtimeId) }

    suspend fun book(showtimeId: String, seatIds: List<String>): BookingResult<Booking> =
        call { api.createBooking(CreateBookingRequest(showtimeId, seatIds)) }

    private suspend fun <T> call(request: suspend () -> T): BookingResult<T> = try {
        BookingResult.Success(request())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (exception: Exception) {
        val error = exception.toApiError()
        // El servidor ya no reconoce el token: la sesión del dispositivo no sirve (spec app 002, escenario 9)
        if (error is ApiError.Problem && error.type == ProblemTypes.UNAUTHENTICATED) sessionStore.clear()
        BookingResult.Failed(error)
    }
}
