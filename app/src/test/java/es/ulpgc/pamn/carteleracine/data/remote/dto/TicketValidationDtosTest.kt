package es.ulpgc.pamn.carteleracine.data.remote.dto

import es.ulpgc.pamn.carteleracine.data.remote.ApiJson
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class TicketValidationDtosTest {
    private val validValidation = """{"ticketId":"t1","showtimeId":"sh1",
        "movieTitle":"Dune","cinemaName":"Cine Las Arenas","hallName":"Sala 3",
        "startsAt":"2026-12-10T20:30:00Z","seat":{"id":"s1","row":"F","number":12},
        "validatedAt":"2026-12-10T20:05:00Z"}"""

    @Test fun `decodifica una validacion correcta del contrato`() {
        val validation = ApiJson.decodeFromString<TicketValidation>(validValidation)
        assertEquals("sh1", validation.showtimeId)
        assertEquals(12, validation.seat.number)
    }

    @Test fun `decodifica un rechazo con la hora del primer uso`() {
        val problem = ApiJson.decodeFromString<ProblemDetail>(
            """{"type":"/problems/ticket-already-used","title":"x","status":409,
               "firstUsedAt":"2026-12-10T20:05:00Z"}""",
        )
        assertEquals("/problems/ticket-already-used", problem.type)
        assertEquals("2026-12-10T20:05:00Z", problem.firstUsedAt)
        assertNull(problem.showtimeStartsAt)
    }

    @Test fun `decodifica un rechazo por horario`() {
        val problem = ApiJson.decodeFromString<ProblemDetail>(
            """{"type":"/problems/ticket-outside-time-window","title":"x","status":409,
               "showtimeStartsAt":"2026-12-10T20:30:00Z"}""",
        )
        assertEquals("2026-12-10T20:30:00Z", problem.showtimeStartsAt)
    }

    @Test fun `un campo obligatorio ausente se detecta`() {
        val json = validValidation.replace("\"showtimeId\":\"sh1\",", "")
        assertThrows(SerializationException::class.java) {
            ApiJson.decodeFromString<TicketValidation>(json)
        }
    }
}
