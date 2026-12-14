package es.ulpgc.pamn.carteleracine.data.catalog

import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearestCinemaTest {
    private val cerca = Cinema("c1", "Cerca", "Calle 1", 28.1393, -15.4371)
    private val lejos = Cinema("c2", "Lejos", "Calle 2", 28.4000, -15.4000)

    @Test fun `la distancia al mismo punto es cero`() {
        assertEquals(0.0, distanceKm(28.1393, -15.4371, 28.1393, -15.4371), 0.001)
    }

    @Test fun `un grado de latitud son unos 111 km`() {
        assertEquals(111.19, distanceKm(28.0, -15.0, 29.0, -15.0), 0.5)
    }

    @Test fun `elige el cine mas cercano`() {
        assertEquals(cerca, closestCinema(listOf(lejos, cerca), 28.1393, -15.4371))
    }

    @Test fun `sin cines no hay resultado`() {
        assertNull(closestCinema(emptyList(), 28.0, -15.0))
    }
}
