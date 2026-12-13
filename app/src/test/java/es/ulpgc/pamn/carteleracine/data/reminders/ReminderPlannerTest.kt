package es.ulpgc.pamn.carteleracine.data.reminders

import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ReminderPlannerTest {
    private val now = Instant.parse("2026-12-13T18:00:00Z")
    private val scheduler = FakeReminderScheduler()
    private val planner = ReminderPlanner(scheduler, Clock.fixed(now, ZoneOffset.UTC))

    private fun ticket(
        id: String = "t1",
        startsAt: String = "2026-12-13T20:30:00Z",
        status: TicketStatus = TicketStatus.VALID,
        hall: String = "Sala 3",
    ) = Ticket(
        id = id,
        movieTitle = "Dune",
        posterUrl = "",
        cinemaName = "Cine 1",
        hallName = hall,
        startsAt = startsAt,
        seat = SeatLabel("s-$id", "F", 12),
        qrCode = "v1.$id.firma",
        status = status,
        usedAt = if (status == TicketStatus.USED) "2026-12-13T20:45:00Z" else null,
    )

    private suspend fun sync(tickets: List<Ticket>, disabled: Set<String> = emptySet()) =
        planner.sync(tickets) { id -> id !in disabled }

    @Test fun `programa una hora antes del inicio`() = runTest {
        sync(listOf(ticket()))
        val reminder = scheduler.scheduled.single()
        assertEquals("t1", reminder.ticketId)
        assertEquals(Instant.parse("2026-12-13T19:30:00Z"), reminder.at)
        assertEquals("Dune", reminder.movieTitle)
    }

    @Test fun `no programa con menos de una hora`() = runTest {
        sync(listOf(ticket(startsAt = "2026-12-13T18:30:00Z")))
        assertEquals(0, scheduler.scheduled.size)
    }

    @Test fun `no programa entradas usadas`() = runTest {
        sync(listOf(ticket(status = TicketStatus.USED)))
        assertEquals(0, scheduler.scheduled.size)
    }

    @Test fun `no programa sesiones ya empezadas`() = runTest {
        sync(listOf(ticket(startsAt = "2026-12-13T17:00:00Z")))
        assertEquals(0, scheduler.scheduled.size)
    }

    @Test fun `agrupa las entradas de la misma sesión`() = runTest {
        sync(listOf(ticket("t1"), ticket("t2")))
        assertEquals(listOf("t1"), scheduler.scheduled.map { it.ticketId })
    }

    @Test fun `una sesión con todas las entradas desactivadas no se programa`() = runTest {
        sync(listOf(ticket("t1"), ticket("t2")), disabled = setOf("t1", "t2"))
        assertEquals(0, scheduler.scheduled.size)
    }

    @Test fun `basta una entrada activa en la sesión`() = runTest {
        sync(listOf(ticket("t1"), ticket("t2")), disabled = setOf("t1"))
        assertEquals(listOf("t2"), scheduler.scheduled.map { it.ticketId })
    }

    @Test fun `dos sesiones distintas se programan por separado`() = runTest {
        sync(listOf(ticket("t1"), ticket("t2", hall = "Sala 1")))
        assertEquals(listOf("t1", "t2"), scheduler.scheduled.map { it.ticketId })
    }

    @Test fun `cancela lo anterior antes de reprogramar`() = runTest {
        sync(listOf(ticket()))
        sync(listOf(ticket()))
        assertEquals(2, scheduler.cancelCalls)
    }
}

class FakeReminderScheduler : ReminderScheduler {
    data class Reminder(
        val ticketId: String,
        val sessionKey: String,
        val movieTitle: String,
        val at: Instant,
    )

    val scheduled = mutableListOf<Reminder>()
    var cancelCalls = 0

    override fun schedule(ticketId: String, sessionKey: String, movieTitle: String, at: Instant) {
        scheduled += Reminder(ticketId, sessionKey, movieTitle, at)
    }

    override fun cancelAll() {
        cancelCalls++
        scheduled.clear()
    }
}
