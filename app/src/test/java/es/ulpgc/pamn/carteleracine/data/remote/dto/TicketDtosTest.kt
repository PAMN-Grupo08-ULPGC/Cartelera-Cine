package es.ulpgc.pamn.carteleracine.data.remote.dto

import es.ulpgc.pamn.carteleracine.data.remote.ApiJson
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class TicketDtosTest {
    private val validTicket = """{"id":"t1","movieTitle":"Dune",
        "posterUrl":"https://example.com/dune.jpg","cinemaName":"Cine Las Arenas",
        "hallName":"Sala 3","startsAt":"2026-12-10T20:30:00Z",
        "seat":{"id":"s1","row":"F","number":12},"qrCode":"v1.t1.firma",
        "status":"VALID"}"""

    @Test fun `decodifica una entrada valida del contrato`() {
        val ticket = ApiJson.decodeFromString<Ticket>(validTicket)
        assertEquals("Dune", ticket.movieTitle)
        assertEquals(12, ticket.seat.number)
        assertEquals(TicketStatus.VALID, ticket.status)
        assertNull(ticket.usedAt)
    }

    @Test fun `decodifica una entrada usada con su fecha`() {
        val json = validTicket.replace(
            "\"status\":\"VALID\"",
            "\"status\":\"USED\",\"usedAt\":\"2026-12-10T20:45:00Z\"",
        )
        val ticket = ApiJson.decodeFromString<Ticket>(json)
        assertEquals(TicketStatus.USED, ticket.status)
        assertEquals("2026-12-10T20:45:00Z", ticket.usedAt)
    }

    @Test fun `decodifica una compra con sus entradas`() {
        val json = """{"id":"p1","purchasedAt":"2026-12-01T10:00:00Z",
            "movieTitle":"Dune","cinemaName":"Cine Las Arenas",
            "startsAt":"2026-12-10T20:30:00Z","totalCents":1500,
            "tickets":[$validTicket]}"""
        val purchase = ApiJson.decodeFromString<Purchase>(json)
        assertEquals(1500, purchase.totalCents)
        assertEquals(1, purchase.tickets.size)
        assertEquals("t1", purchase.tickets.single().id)
    }

    @Test fun `ignora campos que el contrato no define`() {
        val json = validTicket.replace("\"status\":\"VALID\"",
            "\"status\":\"VALID\",\"extra\":\"ignorado\"")
        assertEquals("Dune", ApiJson.decodeFromString<Ticket>(json).movieTitle)
    }

    @Test fun `un campo obligatorio ausente se detecta`() {
        val json = validTicket.replace("\"qrCode\":\"v1.t1.firma\",", "")
        assertThrows(SerializationException::class.java) {
            ApiJson.decodeFromString<Ticket>(json)
        }
    }
}
