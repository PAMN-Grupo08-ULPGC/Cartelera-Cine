package es.ulpgc.pamn.carteleracine.ui.worker.scan

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class ValidationFormattingTest {
    private val madrid = ZoneId.of("Europe/Madrid")

    @Test fun `formatea una fecha del contrato en la zona indicada`() {
        assertEquals("10 dic 2026 · 21:30", formatDateTime("2026-12-10T20:30:00Z", madrid))
    }

    @Test fun `un valor ilegible se muestra tal cual`() {
        assertEquals("v1.no-es-fecha", formatDateTime("v1.no-es-fecha", madrid))
    }
}
