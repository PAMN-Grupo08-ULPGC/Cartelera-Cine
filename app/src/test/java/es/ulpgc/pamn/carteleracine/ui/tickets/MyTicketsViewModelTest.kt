package es.ulpgc.pamn.carteleracine.ui.tickets

import es.ulpgc.pamn.carteleracine.data.reminders.FakeReminderScheduler
import es.ulpgc.pamn.carteleracine.data.reminders.ReminderPlanner
import es.ulpgc.pamn.carteleracine.data.tickets.CachedTickets
import es.ulpgc.pamn.carteleracine.data.tickets.TicketCache
import es.ulpgc.pamn.carteleracine.data.tickets.TicketRepository
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.problem
import es.ulpgc.pamn.carteleracine.support.purchase
import es.ulpgc.pamn.carteleracine.support.ticket
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MyTicketsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val cache = MemoryTicketCache()

    private fun viewModel() = MyTicketsViewModel(
        TicketRepository(api, cache, ReminderPlanner(FakeReminderScheduler())),
    )

    @Test fun `al abrir carga las proximas entradas`() = runTest {
        api.onMyTickets = { listOf(ticket("t1")) }
        val viewModel = viewModel()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(TicketListStatus.CONTENT, state.upcoming.status)
        assertEquals("t1", state.upcoming.tickets.single().id)
    }

    @Test fun `sin entradas muestra el estado vacio`() = runTest {
        api.onMyTickets = { emptyList() }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(TicketListStatus.EMPTY, viewModel.uiState.value.upcoming.status)
    }

    @Test fun `sin conexion muestra la cache`() = runTest {
        cache.saved = CachedTickets(upcoming = listOf(ticket("t1")))
        api.onMyTickets = { throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        val upcoming = viewModel.uiState.value.upcoming
        assertEquals(TicketListStatus.OFFLINE, upcoming.status)
        assertTrue(upcoming.fromCache)
    }

    @Test fun `un error de red sin cache muestra error`() = runTest {
        api.onMyTickets = { throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        val upcoming = viewModel.uiState.value.upcoming
        assertEquals(TicketListStatus.ERROR, upcoming.status)
        assertEquals(TicketsUiError.NETWORK, upcoming.error)
    }

    @Test fun `un 401 navega al inicio de sesion y se consume`() = runTest {
        api.onMyTickets = { throw problem(401, "/problems/unauthenticated") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(TicketsNavigation.Login, viewModel.uiState.value.navigation)
        viewModel.consumeNavigation()
        assertNull(viewModel.uiState.value.navigation)
    }

    @Test fun `un 403 navega al inicio del rol`() = runTest {
        api.onMyTickets = { throw problem(403, "/problems/forbidden") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(TicketsNavigation.RoleHome, viewModel.uiState.value.navigation)
    }

    @Test fun `el historial se pide solo al abrir su pestana`() = runTest {
        api.onMyTickets = { emptyList() }
        api.onMyPurchases = { listOf(purchase(ticket("t2"))) }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(0, api.purchasesCalls)

        viewModel.selectTab(TicketsTab.HISTORY)
        advanceUntilIdle()
        assertEquals(1, api.purchasesCalls)

        viewModel.selectTab(TicketsTab.UPCOMING)
        viewModel.selectTab(TicketsTab.HISTORY)
        advanceUntilIdle()
        assertEquals(1, api.purchasesCalls)
        assertEquals(PurchaseListStatus.CONTENT, viewModel.uiState.value.history?.status)
    }

    @Test fun `un historial vacio no es un error`() = runTest {
        api.onMyTickets = { emptyList() }
        api.onMyPurchases = { emptyList() }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.selectTab(TicketsTab.HISTORY)
        advanceUntilIdle()
        assertEquals(PurchaseListStatus.EMPTY, viewModel.uiState.value.history?.status)
    }

    @Test fun `el reintento recarga solo su pestana`() = runTest {
        api.onMyTickets = { emptyList() }
        api.onMyPurchases = { emptyList() }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.selectTab(TicketsTab.HISTORY)
        advanceUntilIdle()

        viewModel.retryUpcoming()
        advanceUntilIdle()
        assertEquals(2, api.ticketsCalls)
        assertEquals(1, api.purchasesCalls)
    }

    @Test fun `despliega y pliega una compra`() = runTest {
        val viewModel = viewModel()
        viewModel.togglePurchase("p1")
        assertEquals("p1", viewModel.uiState.value.expandedPurchaseId)
        viewModel.togglePurchase("p1")
        assertNull(viewModel.uiState.value.expandedPurchaseId)
    }

    @Test fun `seleccionar una entrada pide abrir su detalle`() = runTest {
        val viewModel = viewModel()
        viewModel.onTicketSelected("t1")
        assertEquals(TicketsNavigation.TicketDetail("t1"), viewModel.uiState.value.navigation)
    }
}

private class MemoryTicketCache(var saved: CachedTickets? = null) : TicketCache {
    override suspend fun load(): CachedTickets? = saved
    override suspend fun save(tickets: CachedTickets) { saved = tickets }
}
