package es.ulpgc.pamn.carteleracine.ui.detail

import es.ulpgc.pamn.carteleracine.data.remote.dto.ShowtimeSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ShowtimeFormattingTest {
    private val today = LocalDate.of(2026, 12, 10)

    private fun session(id: String, startsAt: String, soldOut: Boolean = false) =
        ShowtimeSummary(id, startsAt, "Sala 3", 750, soldOut)

    @Test fun `agrupa por dia y ordena por hora`() {
        val days = groupShowtimesByDay(
            listOf(
                session("s3", "2026-12-11T18:00:00Z"),
                session("s1", "2026-12-10T19:30:00Z"),
                session("s2", "2026-12-10T17:00:00Z"),
            ),
            today,
            ZoneOffset.UTC,
        )
        assertEquals(
            listOf(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11)),
            days.map { it.date },
        )
        assertEquals(listOf("Hoy", "Mañana"), days.map { it.label })
        assertEquals(listOf("s2", "s1"), days.first().showtimes.map { it.id })
    }

    @Test fun `etiqueta el resto de dias con dia de la semana y fecha`() {
        assertEquals("Sáb 12 dic", dayLabel(LocalDate.of(2026, 12, 12), today))
    }

    @Test fun `la zona horaria puede cambiar el dia`() {
        val days = groupShowtimesByDay(
            listOf(session("s1", "2026-12-05T23:30:00Z")),
            today,
            ZoneId.of("Europe/Madrid"),
        )
        assertEquals(LocalDate.of(2026, 12, 6), days.single().date)
    }

    @Test fun `formatea la hora en 24 horas`() {
        assertEquals("19:30", formatShowtimeTime("2026-12-05T19:30:00Z", ZoneOffset.UTC))
        assertNull(formatShowtimeTime("no-es-fecha", ZoneOffset.UTC))
    }

    @Test fun `descarta fechas ilegibles`() {
        val days = groupShowtimesByDay(listOf(session("s1", "no-es-fecha")), today, ZoneOffset.UTC)
        assertEquals(emptyList<ShowtimeDay>(), days)
    }

    @Test fun `formatea precios en euros`() {
        assertEquals("0,00 €", formatPrice(0))
        assertEquals("7,50 €", formatPrice(750))
        assertEquals("12,05 €", formatPrice(1205))
    }

    @Test fun `separa las sesiones disponibles de las agotadas`() {
        val day = ShowtimeDay(
            LocalDate.of(2026, 12, 10),
            "Hoy",
            listOf(
                session("s1", "2026-12-10T19:30:00Z"),
                session("s2", "2026-12-10T21:00:00Z", soldOut = true),
            ),
        )
        assertEquals(listOf("s1"), availableShowtimes(day).map { it.id })
    }
}
