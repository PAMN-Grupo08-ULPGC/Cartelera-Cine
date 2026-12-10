package es.ulpgc.pamn.carteleracine.ui.payment

import es.ulpgc.pamn.carteleracine.data.booking.Checkout
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.booking
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    // La reserva de prueba caduca a las 19:00:00; el reloj arranca 8 minutos antes
    private val start = Instant.parse("2026-12-20T18:52:00Z")
    private val checkout = Checkout(booking, "Dune", "Sala 1", "2026-12-20T19:45:00Z")

    /** El reloj avanza con el tiempo virtual del test. */
    private fun TestScope.viewModel(checkout: Checkout? = this@PaymentViewModelTest.checkout) =
        PaymentViewModel(checkout, now = { start.plusMillis(testScheduler.currentTime) })

    @Test fun `muestra la reserva y el tiempo va bajando`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        runCurrent()
        assertEquals(checkout, viewModel.uiState.value.checkout)
        assertEquals(480, viewModel.uiState.value.remainingSeconds)
        advanceTimeBy(61_000)
        runCurrent()
        assertEquals(419, viewModel.uiState.value.remainingSeconds)
    }

    @Test fun `al llegar a cero la reserva caduca`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        advanceTimeBy(480_000)
        runCurrent()
        assertEquals(0, viewModel.uiState.value.remainingSeconds)
        assertEquals(PaymentPhase.EXPIRED, viewModel.uiState.value.phase)
    }

    @Test fun `sin datos de la reserva no se puede pagar`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel(checkout = null)
        runCurrent()
        assertEquals(PaymentPhase.UNAVAILABLE, viewModel.uiState.value.phase)
    }
}
