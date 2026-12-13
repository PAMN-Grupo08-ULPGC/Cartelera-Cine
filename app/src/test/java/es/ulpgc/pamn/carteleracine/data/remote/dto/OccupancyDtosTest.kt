package es.ulpgc.pamn.carteleracine.data.remote.dto

import es.ulpgc.pamn.carteleracine.data.remote.ApiJson
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OccupancyDtosTest {
    private val showtime = """{"id":"sh1","movieTitle":"Dune","hallName":"Sala 3",
        "startsAt":"2026-12-05T20:30:00Z","extra":"ignorado"}"""
    private val occupancy = """{"showtimeId":"sh1","capacity":180,
        "soldCount":124,"validatedCount":87,"extra":"ignorado"}"""

    @Test fun `decodifica una sesion del contrato`() {
        val result = ApiJson.decodeFromString<CinemaShowtime>(showtime)
        assertEquals("Sala 3", result.hallName)
    }

    @Test fun `decodifica el aforo del contrato`() {
        val result = ApiJson.decodeFromString<Occupancy>(occupancy)
        assertEquals(180, result.capacity)
        assertEquals(124, result.soldCount)
        assertEquals(87, result.validatedCount)
    }

    @Test fun `un campo obligatorio ausente se detecta`() {
        val json = occupancy.replace("\"soldCount\":124,", "")
        assertThrows(SerializationException::class.java) {
            ApiJson.decodeFromString<Occupancy>(json)
        }
    }
}
