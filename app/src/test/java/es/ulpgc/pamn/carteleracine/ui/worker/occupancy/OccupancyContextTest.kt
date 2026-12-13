package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OccupancyContextTest {
    private val context = OccupancyContext(
        movieTitle = "Dune",
        cinemaName = "Cine Las Arenas",
        hallName = "Sala 3",
        startsAt = "2026-12-05T20:30:00Z",
    )

    @Test fun `guarda y recupera el contexto completo`() {
        val handle = SavedStateHandle()
        handle.saveOccupancyContext(context)
        assertEquals(context, handle.readOccupancyContext())
    }

    @Test fun `sin contexto devuelve null`() {
        assertNull(SavedStateHandle().readOccupancyContext())
    }

    @Test fun `un contexto incompleto devuelve null`() {
        val handle = SavedStateHandle()
        handle.set("occupancy.movieTitle", "Dune")
        assertNull(handle.readOccupancyContext())
    }
}
