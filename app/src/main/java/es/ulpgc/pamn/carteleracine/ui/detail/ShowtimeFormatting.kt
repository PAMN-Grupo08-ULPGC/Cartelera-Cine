package es.ulpgc.pamn.carteleracine.ui.detail

import es.ulpgc.pamn.carteleracine.data.remote.dto.ShowtimeSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Sesiones de un día concreto, ya ordenadas por hora. */
data class ShowtimeDay(
    val date: LocalDate,
    val label: String,
    val showtimes: List<ShowtimeSummary>,
)

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale.forLanguageTag("es-ES"))

/** Agrupa por día local y ordena por instante; descarta fechas ilegibles. */
fun groupShowtimesByDay(
    showtimes: List<ShowtimeSummary>,
    today: LocalDate,
    zone: ZoneId,
): List<ShowtimeDay> =
    showtimes
        .mapNotNull { showtime ->
            parseInstant(showtime.startsAt)?.let { instant -> instant to showtime }
        }
        .sortedBy { it.first }
        .groupBy { (instant, _) -> instant.atZone(zone).toLocalDate() }
        .toSortedMap()
        .map { (date, entries) ->
            ShowtimeDay(date, dayLabel(date, today), entries.map { it.second })
        }

fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Hoy"
    today.plusDays(1) -> "Mañana"
    else -> date.format(dateFormatter).replaceFirstChar { it.titlecase() }
}

fun formatShowtimeTime(startsAt: String, zone: ZoneId): String? =
    parseInstant(startsAt)?.atZone(zone)?.format(timeFormatter)

/** Precio del contrato en céntimos a euros: 750 -> «7,50 €». */
fun formatPrice(priceCents: Int): String =
    "${priceCents / 100},${(priceCents % 100).toString().padStart(2, '0')} €"

/** Solo las sesiones que se pueden elegir. */
fun availableShowtimes(day: ShowtimeDay): List<ShowtimeSummary> =
    day.showtimes.filterNot { it.isSoldOut }

private fun parseInstant(value: String): Instant? =
    runCatching { Instant.parse(value) }.getOrNull()
