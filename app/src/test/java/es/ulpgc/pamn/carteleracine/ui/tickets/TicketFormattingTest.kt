package es.ulpgc.pamn.carteleracine.ui.tickets

import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class TicketFormattingTest {
    private val madrid = ZoneId.of("Europe/Madrid")

    @Test fun `formatea la hora de la sesion en la zona indicada`() {
        assertEquals("10 dic 2026 · 09:05", formatSession("2026-12-10T08:05:00Z", madrid))
        assertEquals("10 dic 2026 · 21:30", formatSession("2026-12-10T20:30:00Z", madrid))
    }

    @Test fun `la medianoche pasa al dia siguiente`() {
        assertEquals("11 dic 2026 · 00:30", formatSession("2026-12-10T23:30:00Z", madrid))
    }

    @Test fun `el cambio de mes no rompe la fecha`() {
        assertEquals("1 dic 2026 · 00:30", formatSession("2026-11-30T23:30:00Z", madrid))
    }

    @Test fun `formatea la fecha de compra`() {
        assertEquals("1 dic 2026", formatPurchaseDate("2026-12-01T10:00:00Z", madrid))
    }

    @Test fun `formatea el precio en euros`() {
        assertEquals("0,00 €", formatPrice(0))
        assertEquals("7,50 €", formatPrice(750))
        assertEquals("9,99 €", formatPrice(999))
        assertEquals("15,00 €", formatPrice(1500))
    }

    @Test fun `el numero de entradas concuerda en singular y plural`() {
        assertEquals("1 entrada", formatTicketCount(1))
        assertEquals("3 entradas", formatTicketCount(3))
    }

    @Test fun `etiqueta el estado de la entrada`() {
        assertEquals("Válida", statusLabel(TicketStatus.VALID))
        assertEquals("Usada", statusLabel(TicketStatus.USED))
    }

    @Test fun `una fecha ilegible se muestra tal cual`() {
        assertEquals("no-es-fecha", formatSession("no-es-fecha", madrid))
    }
}
