package es.ulpgc.pamn.carteleracine.ui.tickets

import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val esES = Locale.forLanguageTag("es-ES")
private val sessionFormat = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", esES)
private val purchaseFormat = DateTimeFormatter.ofPattern("d MMM yyyy", esES)

/** Fecha y hora de la sesión en la zona del dispositivo, a partir del ISO-8601 del contrato. */
fun formatSession(startsAt: String, zone: ZoneId = ZoneId.systemDefault()): String =
    formatDate(startsAt, sessionFormat, zone)

/** Fecha de compra del historial. */
fun formatPurchaseDate(purchasedAt: String, zone: ZoneId = ZoneId.systemDefault()): String =
    formatDate(purchasedAt, purchaseFormat, zone)

/** Importe en céntimos → `7,50 €`. */
fun formatPrice(cents: Int): String =
    "${cents / 100},${(cents % 100).toString().padStart(2, '0')} €"

fun formatTicketCount(count: Int): String = if (count == 1) "1 entrada" else "$count entradas"

fun statusLabel(status: TicketStatus): String = when (status) {
    TicketStatus.VALID -> "Válida"
    TicketStatus.USED -> "Usada"
}

private fun formatDate(value: String, formatter: DateTimeFormatter, zone: ZoneId): String =
    runCatching { Instant.parse(value).atZone(zone).format(formatter) }.getOrDefault(value)
