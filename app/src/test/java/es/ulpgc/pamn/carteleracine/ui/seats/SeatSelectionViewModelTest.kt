package es.ulpgc.pamn.carteleracine.ui.seats

import es.ulpgc.pamn.carteleracine.data.booking.BookingRepository
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.seatMapOf
import es.ulpgc.pamn.carteleracine.ui.state.UiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SeatSelectionViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val api = FakeApiService().apply { onSeatMap = { seatMapOf() } }
    private val sessionStore = InMemorySessionStore()
    private fun viewModel() = SeatSelectionViewModel("showtime-1", BookingRepository(api, sessionStore))
    private fun SeatSelectionViewModel.toggle(id: String) =
        toggleSeat((uiState.value.map as UiState.Success).data.seats.first { it.id == id })

    @Test fun `carga el mapa con el total a cero`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(UiState.Success(seatMapOf()), viewModel.uiState.value.map)
        assertEquals(0, viewModel.uiState.value.totalCents)
    }

    @Test fun `sin red muestra el error y reintentar lo carga`() = runTest(mainDispatcher.dispatcher) {
        api.onSeatMap = { throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(UiState.Error(SeatNotice.NETWORK.name), viewModel.uiState.value.map)
        api.onSeatMap = { seatMapOf() }
        viewModel.load()
        advanceUntilIdle()
        assertEquals(UiState.Success(seatMapOf()), viewModel.uiState.value.map)
    }

    @Test fun `elegir suma al total y volver a pulsar lo quita`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.toggle("s1")
        viewModel.toggle("s2")
        assertEquals(1500, viewModel.uiState.value.totalCents)
        viewModel.toggle("s1")
        assertEquals(setOf("s2"), viewModel.uiState.value.selectedIds)
    }

    @Test fun `un asiento ocupado no se selecciona`() = runTest(mainDispatcher.dispatcher) {
        api.onSeatMap = { seatMapOf(sold = setOf("s1")) }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.toggle("s1")
        assertEquals(emptySet<String>(), viewModel.uiState.value.selectedIds)
    }

    @Test fun `no deja pasar de ocho asientos`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        (1..9).forEach { viewModel.toggle("s$it") }
        assertEquals(MAX_SEATS, viewModel.uiState.value.selectedIds.size)
        assertEquals(SeatNotice.MAX_REACHED, viewModel.uiState.value.notice)
    }
}
