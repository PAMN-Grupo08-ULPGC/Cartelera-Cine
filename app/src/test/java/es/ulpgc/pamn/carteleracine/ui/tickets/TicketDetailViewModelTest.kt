package es.ulpgc.pamn.carteleracine.ui.tickets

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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TicketDetailViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val cache = DetailMemoryTicketCache()

    private fun viewModel(id: String = "t1") =
        TicketDetailViewModel(id, TicketRepository(api, cache))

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
}

private class DetailMemoryTicketCache(var saved: CachedTickets? = null) : TicketCache {
    override suspend fun load(): CachedTickets? = saved
    override suspend fun save(tickets: CachedTickets) { saved = tickets }
}
