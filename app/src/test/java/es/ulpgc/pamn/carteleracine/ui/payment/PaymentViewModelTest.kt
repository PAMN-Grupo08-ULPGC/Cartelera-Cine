package es.ulpgc.pamn.carteleracine.ui.payment

import es.ulpgc.pamn.carteleracine.data.booking.BookingRepository
import es.ulpgc.pamn.carteleracine.data.booking.Checkout
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.booking
import es.ulpgc.pamn.carteleracine.support.problem
import es.ulpgc.pamn.carteleracine.support.purchase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    // La reserva de prueba caduca a las 19:00:00; el reloj arranca 8 minutos antes
    private val start = Instant.parse("2026-12-20T18:52:00Z")
    private val checkout = Checkout(booking, "Dune", "Sala 1", "2026-12-20T19:45:00Z")

    private val api = FakeApiService().apply { onPay = { purchase } }

    /** El reloj avanza con el tiempo virtual del test. */
    private fun TestScope.viewModel(checkout: Checkout? = this@PaymentViewModelTest.checkout) =
        PaymentViewModel(checkout, BookingRepository(api, InMemorySessionStore())) {
            start.plusMillis(testScheduler.currentTime)
        }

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

    @Test fun `pagar muestra la compra`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.pay()
        runCurrent()
        assertEquals(PaymentPhase.PAID, viewModel.uiState.value.phase)
        assertEquals(purchase, viewModel.uiState.value.purchase)
    }

    @Test fun `dos pulsaciones envian un solo pago`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.pay()
        viewModel.pay()
        runCurrent()
        assertEquals(listOf("booking-1"), api.paidBookingIds)
    }

    @Test fun `si el servidor dice que caduco no se puede pagar`() = runTest(mainDispatcher.dispatcher) {
        api.onPay = { throw problem(410, ProblemTypes.BOOKING_EXPIRED) }
        val viewModel = viewModel()
        viewModel.pay()
        runCurrent()
        assertEquals(PaymentPhase.EXPIRED, viewModel.uiState.value.phase)
    }

    @Test fun `sin red se puede reintentar aunque la cuenta llegue a cero`() = runTest(mainDispatcher.dispatcher) {
        api.onPay = { throw IOException("sin red") }
        val viewModel = viewModel()
        viewModel.pay()
        advanceTimeBy(480_000)
        runCurrent()
        assertEquals(PaymentPhase.READY, viewModel.uiState.value.phase)
        assertEquals(PaymentNotice.NETWORK, viewModel.uiState.value.notice)
        api.onPay = { purchase }
        viewModel.pay()
        runCurrent()
        assertEquals(PaymentPhase.PAID, viewModel.uiState.value.phase)
    }

    @Test fun `volver atras cancela la reserva y cierra`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = viewModel()
        viewModel.cancel()
        runCurrent()
        assertEquals(listOf("booking-1"), api.cancelledBookingIds)
        assertTrue(viewModel.uiState.value.isClosed)
    }

    @Test fun `si falla la cancelacion se vuelve igualmente`() = runTest(mainDispatcher.dispatcher) {
        api.onCancel = { throw IOException("sin red") }
        val viewModel = viewModel()
        viewModel.cancel()
        runCurrent()
        assertTrue(viewModel.uiState.value.isClosed)
    }

    @Test fun `si al cancelar ya estaba pagada muestra la compra`() = runTest(mainDispatcher.dispatcher) {
        val body = """{"type":"${ProblemTypes.BOOKING_ALREADY_PAID}","title":"x","status":409}"""
        api.onCancel = { Response.error(409, body.toResponseBody()) }
        val viewModel = viewModel()
        viewModel.cancel()
        runCurrent()
        assertEquals(PaymentPhase.PAID, viewModel.uiState.value.phase)
        assertEquals(purchase, viewModel.uiState.value.purchase)
    }

    @Test fun `un token no reconocido avisa de sesion caducada`() = runTest(mainDispatcher.dispatcher) {
        api.onPay = { throw problem(401, ProblemTypes.UNAUTHENTICATED) }
        val viewModel = viewModel()
        viewModel.pay()
        runCurrent()
        assertTrue(viewModel.uiState.value.isSessionExpired)
    }
}
