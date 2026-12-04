package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.bookings.SeatLabel
import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TicketDtosTest {

    private fun ticket(status: TicketStatus, usedAt: String?) = TicketResponse(
        id = "3f2b8c1e-7a4d-4e9b-9c2a-1d5e6f708192", movieTitle = "Dune", posterUrl = "https://example.com/dune.jpg",
        cinemaName = "Cine Las Arenas", hallName = "Sala 3", startsAt = "2026-12-24T20:00:00Z",
        seat = SeatLabel("5e2a8c1e-7a4d-4e9b-9c2a-1d5e6f708193", "F", 7), qrCode = "v1.qr",
        status = status, usedAt = usedAt,
    )

    @Test
    fun `a valid ticket has no usedAt field in the JSON`() {
        val json = AppJson.encodeToString(TicketResponse.serializer(), ticket(TicketStatus.VALID, usedAt = null))
        assertFalse("usedAt" in json, json)
        assertTrue("\"status\":\"VALID\"" in json, json)
    }

    @Test
    fun `a used ticket includes usedAt`() {
        val json = AppJson.encodeToString(TicketResponse.serializer(), ticket(TicketStatus.USED, "2026-12-24T19:45:00Z"))
        assertTrue("\"usedAt\":\"2026-12-24T19:45:00Z\"" in json, json)
    }
}
