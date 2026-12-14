package es.ulpgc.pamn.carteleracine.data.reminders

import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import java.time.Clock
import java.time.Duration
import java.time.Instant

/** Identifica una sesión: el contrato de `Ticket` no trae `showtimeId`. */
data class SessionKey(
    val cinemaName: String,
    val hallName: String,
    val startsAt: String,
    val movieTitle: String,
) {
    val value: String get() = "$cinemaName|$hallName|$startsAt|$movieTitle"
}

/**
 * Decide qué avisos se programan: una hora antes, solo entradas válidas y
 * futuras, y uno por sesión mientras alguna de sus entradas lo tenga activo.
 */
class ReminderPlanner(
    private val scheduler: ReminderScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    /** Recalcula todos los avisos: cancela los anteriores y programa los que tocan. */
    suspend fun sync(tickets: List<Ticket>, isEnabled: suspend (String) -> Boolean) {
        val now = clock.instant()
        scheduler.cancelAll()
        tickets
            .filter { it.status == TicketStatus.VALID }
            .mapNotNull { ticket -> reminderOf(ticket, now) }
            .groupBy { it.key }
            .forEach { (key, group) ->
                val chosen = group.firstOrNull { isEnabled(it.ticket.id) } ?: return@forEach
                scheduler.schedule(
                    ticketId = chosen.ticket.id,
                    sessionKey = key.value,
                    movieTitle = key.movieTitle,
                    at = chosen.at,
                )
            }
    }

    private fun reminderOf(ticket: Ticket, now: Instant): Reminder? {
        val start = runCatching { Instant.parse(ticket.startsAt) }.getOrNull() ?: return null
        val at = start.minus(LEAD_TIME)
        if (!at.isAfter(now)) return null
        return Reminder(
            ticket = ticket,
            at = at,
            key = SessionKey(ticket.cinemaName, ticket.hallName, ticket.startsAt, ticket.movieTitle),
        )
    }

    companion object {
        /** El aviso llega una hora antes del inicio (RF-12). */
        val LEAD_TIME: Duration = Duration.ofHours(1)
    }
}

private class Reminder(val ticket: Ticket, val at: Instant, val key: SessionKey)
