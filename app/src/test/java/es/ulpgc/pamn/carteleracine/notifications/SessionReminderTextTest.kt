package es.ulpgc.pamn.carteleracine.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionReminderTextTest {
    @Test fun `el texto incluye el titulo de la pelicula`() {
        assertEquals(
            "Tienes una entrada para «Dune», que empieza en una hora.",
            sessionReminderText("Dune"),
        )
    }
}
