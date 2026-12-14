package es.ulpgc.pamn.carteleracine.ui.tickets

import es.ulpgc.pamn.carteleracine.data.reminders.FakeReminderScheduler
import es.ulpgc.pamn.carteleracine.data.reminders.ReminderPlanner
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import es.ulpgc.pamn.carteleracine.data.tickets.CachedTickets
import es.ulpgc.pamn.carteleracine.data.tickets.TicketCache
import es.ulpgc.pamn.carteleracine.data.tickets.TicketRepository
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.problem
import es.ulpgc.pamn.carteleracine.support.ticket
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class TicketDetailViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val cache = DetailMemoryTicketCache()
    private val scheduler = FakeReminderScheduler()
    private val clock = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC)

    private fun viewModel(
        id: String = "t1",
        notificationsAllowed: Boolean = true,
    ) = TicketDetailViewModel(
        id,
        TicketRepository(api, cache, ReminderPlanner(scheduler, clock)),
        ReminderPlanner(scheduler, clock),
        notificationsAllowed = { notificationsAllowed },
        now = { clock.instant() },
    )

    @Test fun `muestra la entrada guardada`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(TicketDetailStatus.CONTENT, viewModel.uiState.value.status)
        assertEquals("t1", viewModel.uiState.value.ticket?.id)
        assertTrue(viewModel.uiState.value.fromCache)
    }

    @Test fun `informa si la entrada no existe`() = runTest {
        api.onMyTickets = { emptyList() }
        api.onMyPurchases = { emptyList() }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(TicketDetailStatus.ERROR, viewModel.uiState.value.status)
        assertEquals(TicketsUiError.NOT_FOUND, viewModel.uiState.value.error)
    }

    @Test fun `un 401 navega al inicio de sesion`() = runTest {
        api.onMyTickets = { throw problem(401, "/problems/unauthenticated") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(TicketsNavigation.Login, viewModel.uiState.value.navigation)
    }

    @Test fun `reintenta la busqueda`() = runTest {
        var calls = 0
        api.onMyTickets = {
            calls++
            if (calls == 1) throw IOException("sin red") else listOf(ticket("t1"))
        }
        api.onMyPurchases = { emptyList() }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(TicketDetailStatus.ERROR, viewModel.uiState.value.status)
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(TicketDetailStatus.CONTENT, viewModel.uiState.value.status)
    }

    @Test fun `el aviso esta activo por defecto en una sesion futura`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canRemind)
        assertTrue(viewModel.uiState.value.reminderEnabled)
    }

    @Test fun `no se avisa de una entrada usada`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1", TicketStatus.USED)))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canRemind)
    }

    @Test fun `no se avisa de una sesion empezada`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        val later = Clock.fixed(Instant.parse("2026-12-10T21:00:00Z"), ZoneOffset.UTC)
        val viewModel = TicketDetailViewModel(
            "t1",
            TicketRepository(api, cache, ReminderPlanner(scheduler, later)),
            ReminderPlanner(scheduler, later),
            now = { later.instant() },
        )
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canRemind)
    }

    @Test fun `desactivar el aviso lo guarda y cancela`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onReminderChange(false)
        advanceUntilIdle()
        assertEquals(false, cache.saved?.reminders?.get("t1"))
        assertFalse(viewModel.uiState.value.reminderEnabled)
        assertTrue(scheduler.cancelCalls > 0)
    }

    @Test fun `sin permiso se informa en el detalle`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        val viewModel = viewModel(notificationsAllowed = false)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.notificationsAllowed)
    }

    @Test fun `compartir una entrada valida empieza y termina`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onShareClick()
        assertTrue(viewModel.uiState.value.isSharing)
        viewModel.onShareFinished()
        assertFalse(viewModel.uiState.value.isSharing)
    }

    @Test fun `no se comparte una entrada usada`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1", TicketStatus.USED)))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onShareClick()
        assertFalse(viewModel.uiState.value.isSharing)
    }

    @Test fun `un error al compartir se muestra y se descarta`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onShareClick()
        viewModel.onShareError()
        assertFalse(viewModel.uiState.value.isSharing)
        assertTrue(viewModel.uiState.value.shareError)
        viewModel.onShareDismissed()
        assertFalse(viewModel.uiState.value.shareError)
    }
}

private class DetailMemoryTicketCache(var saved: CachedTickets? = null) : TicketCache {
    override suspend fun load(): CachedTickets? = saved
    override suspend fun save(tickets: CachedTickets) { saved = tickets }
}
