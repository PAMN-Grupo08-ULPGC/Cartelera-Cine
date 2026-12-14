package es.ulpgc.pamn.carteleracine.backend.bookings

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CreateBookingRequestTest {

    private val showtimeId = UUID.randomUUID().toString()

    private fun seats(count: Int) = List(count) { UUID.randomUUID().toString() }

    private fun errorFields(seatIds: List<String>, showtime: String = showtimeId) =
        CreateBookingRequest(showtime, seatIds).validate().map { it.field }

    @Test
    fun `accepts between 1 and 8 seats`() {
        assertTrue(errorFields(seats(1)).isEmpty())
        assertTrue(errorFields(seats(MAX_SEATS_PER_BOOKING)).isEmpty())
    }

    @Test
    fun `rejects 0 and 9 seats in seatIds`() {
        assertEquals(listOf("seatIds"), errorFields(emptyList()))
        assertEquals(listOf("seatIds"), errorFields(seats(MAX_SEATS_PER_BOOKING + 1)))
    }

    @Test
    fun `rejects a repeated seat in seatIds`() {
        val seat = UUID.randomUUID().toString()
        assertEquals(listOf("seatIds"), errorFields(listOf(seat, seat)))
    }

    @Test
    fun `reports a malformed id in its own field`() {
        assertEquals(listOf("showtimeId"), errorFields(seats(1), showtime = "sesion-1"))
        assertEquals(listOf("seatIds[1]"), errorFields(seats(1) + "A7" + seats(1)))
    }
}
