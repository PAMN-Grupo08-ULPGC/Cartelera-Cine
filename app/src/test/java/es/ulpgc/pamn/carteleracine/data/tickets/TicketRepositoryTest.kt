package es.ulpgc.pamn.carteleracine.data.tickets

import es.ulpgc.pamn.carteleracine.data.reminders.FakeReminderScheduler
import es.ulpgc.pamn.carteleracine.data.reminders.ReminderPlanner
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.problem
import es.ulpgc.pamn.carteleracine.support.purchase
import es.ulpgc.pamn.carteleracine.support.ticket
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class TicketRepositoryTest {
    private val api = FakeApiService()
    private val cache = InMemoryTicketCache()
    private val scheduler = FakeReminderScheduler()
    private val planner = ReminderPlanner(
        scheduler,
        Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC),
    )
    private val repository = TicketRepository(api, cache, planner)

    @Test fun `con red devuelve y guarda las proximas entradas`() = runTest {
        api.onMyTickets = { listOf(ticket("t1")) }
        val result = repository.loadUpcoming() as TicketsResult.Loaded
        assertEquals(false, result.fromCache)
        assertEquals(listOf("t1"), cache.saved?.upcoming?.map { it.id })
    }

    @Test fun `sin red devuelve la cache de proximas`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        api.onMyTickets = { throw IOException("sin red") }
        val result = repository.loadUpcoming() as TicketsResult.Loaded
        assertEquals(true, result.fromCache)
        assertEquals("t1", result.tickets.single().id)
    }

    @Test fun `sin red y sin cache falla con NETWORK`() = runTest {
        api.onMyTickets = { throw IOException("sin red") }
        val result = repository.loadUpcoming() as TicketsResult.Failed
        assertEquals(TicketError.NETWORK, result.error)
    }

    @Test fun `un 401 no usa la cache`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket()))
        api.onMyTickets = { throw problem(401, "/problems/unauthenticated") }
        val result = repository.loadUpcoming() as TicketsResult.Failed
        assertEquals(TicketError.UNAUTHORIZED, result.error)
    }

    @Test fun `un 403 no usa la cache`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket()))
        api.onMyTickets = { throw problem(403, "/problems/forbidden") }
        val result = repository.loadUpcoming() as TicketsResult.Failed
        assertEquals(TicketError.FORBIDDEN, result.error)
    }

    @Test fun `el historial guarda sus entradas para el detalle`() = runTest {
        api.onMyPurchases = { listOf(purchase(ticket("t2"))) }
        repository.loadPurchases()
        assertEquals("t2", repository.cachedTicket("t2")?.id)
    }

    @Test fun `el historial sin red falla con NETWORK`() = runTest {
        api.onMyPurchases = { throw IOException("sin red") }
        val result = repository.loadPurchases() as PurchasesResult.Failed
        assertEquals(TicketError.NETWORK, result.error)
    }

    @Test fun `findTicket la encuentra en cache sin llamar a la api`() = runTest {
        cache.saved = CachedTickets(seen = listOf(ticket("t3")))
        val result = repository.findTicket("t3") as TicketResult.Loaded
        assertEquals(true, result.fromCache)
        assertEquals(0, api.ticketsCalls)
    }

    @Test fun `findTicket recarga si no esta en cache`() = runTest {
        api.onMyTickets = { listOf(ticket("t4")) }
        api.onMyPurchases = { emptyList() }
        val result = repository.findTicket("t4") as TicketResult.Loaded
        assertEquals(false, result.fromCache)
        assertEquals("t4", result.ticket.id)
    }

    @Test fun `findTicket informa si no existe`() = runTest {
        api.onMyTickets = { emptyList() }
        api.onMyPurchases = { emptyList() }
        val result = repository.findTicket("t5") as TicketResult.Failed
        assertEquals(TicketError.NOT_FOUND, result.error)
    }

    @Test fun `el aviso esta activo por defecto`() = runTest {
        assertEquals(true, repository.isReminderEnabled("t1"))
    }

    @Test fun `el interruptor del aviso se recuerda`() = runTest {
        repository.setReminder("t1", false)
        assertEquals(false, repository.isReminderEnabled("t1"))
        repository.setReminder("t1", true)
        assertEquals(true, repository.isReminderEnabled("t1"))
    }

    @Test fun `cargar las proximas entradas conserva los avisos`() = runTest {
        cache.saved = CachedTickets(reminders = mapOf("t1" to false))
        api.onMyTickets = { listOf(ticket("t1")) }
        repository.loadUpcoming()
        assertEquals(false, repository.isReminderEnabled("t1"))
    }

    @Test fun `cargar las proximas entradas reprograma los avisos`() = runTest {
        api.onMyTickets = { listOf(ticket("t1")) }
        repository.loadUpcoming()
        assertEquals(listOf("t1"), scheduler.scheduled.map { it.ticketId })
    }
}

private class InMemoryTicketCache(var saved: CachedTickets? = null) : TicketCache {
    override suspend fun load(): CachedTickets? = saved
    override suspend fun save(tickets: CachedTickets) { saved = tickets }
}
