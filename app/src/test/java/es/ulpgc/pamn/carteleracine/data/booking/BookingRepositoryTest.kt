package es.ulpgc.pamn.carteleracine.data.booking

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.CreateBookingRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.booking
import es.ulpgc.pamn.carteleracine.support.problem
import es.ulpgc.pamn.carteleracine.support.seatMapOf
import es.ulpgc.pamn.carteleracine.support.sessionOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class BookingRepositoryTest {
    private val api = FakeApiService()
    private val sessionStore = InMemorySessionStore().apply { save(sessionOf(Role.CUSTOMER)) }
    private val repository = BookingRepository(api, sessionStore)

    @Test fun `devuelve el mapa de la sesion`() = runTest {
        api.onSeatMap = { seatMapOf() }
        assertEquals(BookingResult.Success(seatMapOf()), repository.seatMap("showtime-1"))
    }

    @Test fun `reservar envia la sesion y los asientos`() = runTest {
        api.onCreateBooking = { booking }
        assertEquals(BookingResult.Success(booking), repository.book("showtime-1", listOf("s1", "s2")))
        assertEquals(listOf(CreateBookingRequest("showtime-1", listOf("s1", "s2"))), api.bookingRequests)
    }

    @Test fun `los dos conflictos llegan como error sin cerrar la sesion`() = runTest {
        for (type in listOf(ProblemTypes.SEATS_UNAVAILABLE, ProblemTypes.SHOWTIME_CLOSED)) {
            api.onCreateBooking = { throw problem(409, type) }
            assertEquals(BookingResult.Failed(ApiError.Problem(type)), repository.book("showtime-1", listOf("s1")))
        }
        assertEquals(sessionOf(Role.CUSTOMER), sessionStore.session.value)
    }

    @Test fun `un token no reconocido borra la sesion`() = runTest {
        api.onSeatMap = { throw problem(401, ProblemTypes.UNAUTHENTICATED) }
        repository.seatMap("showtime-1")
        assertNull(sessionStore.session.value)
    }

    @Test fun `sin red devuelve el error de red`() = runTest {
        api.onSeatMap = { throw IOException("sin red") }
        assertEquals(BookingResult.Failed(ApiError.Network), repository.seatMap("showtime-1"))
    }
}
