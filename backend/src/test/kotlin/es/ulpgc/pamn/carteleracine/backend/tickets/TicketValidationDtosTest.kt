package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.bookings.SeatLabel
import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TicketValidationDtosTest {

    @Test
    fun `a blank qr is invalid`() {
        val errors = TicketValidationRequest("  ").validate()
        assertEquals(listOf("qrCode"), errors.map { it.field })
    }

    @Test
    fun `an oversized qr is rejected`() {
        val errors = TicketValidationRequest("v".repeat(QR_MAX_LENGTH + 1)).validate()
        assertTrue(errors.any { it.field == "qrCode" && it.message.contains("at most") })
    }

    @Test
    fun `a correct qr passes validation`() {
        assertTrue(TicketValidationRequest("v1.3f2b8c1e-7a4d-4e9b-9c2a-1d5e6f708192.firma").validate().isEmpty())
    }

    @Test
    fun `the response keeps the contract field names`() {
        val response = TicketValidationResponse(
            ticketId = "3f2b8c1e-7a4d-4e9b-9c2a-1d5e6f708192",
            showtimeId = "5e2a8c1e-7a4d-4e9b-9c2a-1d5e6f708193",
            movieTitle = "Dune",
            cinemaName = "Cine Las Arenas",
            hallName = "Sala 3",
            startsAt = "2026-12-24T20:00:00Z",
            seat = SeatLabel("6f3c9d2f-1b4e-4a7c-8d9e-0a1b2c3d4e5f", "F", 7),
            validatedAt = "2026-12-24T19:45:00Z",
        )
        val json = AppJson.encodeToString(TicketValidationResponse.serializer(), response)
        assertEquals(response, AppJson.decodeFromString(TicketValidationResponse.serializer(), json))
        assertTrue("\"validatedAt\":\"2026-12-24T19:45:00Z\"" in json, json)
    }

    @Test
    fun `already used carries firstUsedAt`() {
        val error = TicketAlreadyUsedException(Instant.parse("2026-12-24T19:45:00Z"))
        val problem = error.toProblemDetail("/api/v1/ticket-validations")
        assertEquals(409, problem.status)
        assertEquals("2026-12-24T19:45:00Z", problem.firstUsedAt)
        assertEquals("/problems/ticket-already-used", problem.type)
    }

    @Test
    fun `outside the window carries showtimeStartsAt`() {
        val error = TicketOutsideTimeWindowException(Instant.parse("2026-12-24T20:00:00Z"))
        val problem = error.toProblemDetail("/api/v1/ticket-validations")
        assertEquals(409, problem.status)
        assertEquals("2026-12-24T20:00:00Z", problem.showtimeStartsAt)
        assertEquals("/problems/ticket-outside-time-window", problem.type)
    }

    @Test
    fun `an invalid qr is 422`() {
        val problem = TicketInvalidException().toProblemDetail("/api/v1/ticket-validations")
        assertEquals(422, problem.status)
        assertEquals("/problems/ticket-invalid", problem.type)
    }
}
