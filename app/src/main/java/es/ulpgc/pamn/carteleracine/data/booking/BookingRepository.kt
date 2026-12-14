package es.ulpgc.pamn.carteleracine.data.booking

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking
import es.ulpgc.pamn.carteleracine.data.remote.dto.CreateBookingRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatMap
import es.ulpgc.pamn.carteleracine.data.remote.toApiError
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import retrofit2.HttpException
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

    suspend fun pay(bookingId: String): BookingResult<Purchase> = call { api.payBooking(bookingId) }

    suspend fun cancel(bookingId: String): BookingResult<Unit> = call {
        // Un 204 no tiene cuerpo, así que Retrofit no lanza la excepción por sí solo
        val response = api.cancelBooking(bookingId)
        if (!response.isSuccessful) throw HttpException(response)
    }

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
