package es.ulpgc.pamn.carteleracine.ui.payment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.booking.BookingRepository
import es.ulpgc.pamn.carteleracine.data.booking.BookingResult
import es.ulpgc.pamn.carteleracine.data.booking.Checkout
import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

private const val MILLIS_PER_SECOND = 1000L

enum class PaymentPhase { READY, PAYING, CANCELLING, EXPIRED, PAID, UNAVAILABLE }

/** Lo que hay que contarle al usuario; la pantalla elige el texto. */
enum class PaymentNotice { NETWORK, UNEXPECTED }

data class PaymentUiState(
    val checkout: Checkout? = null,
    val remainingSeconds: Long = 0,
    val phase: PaymentPhase = PaymentPhase.READY,
    val notice: PaymentNotice? = null,              // no nulo: el último pago falló y se puede reintentar
    val purchase: Purchase? = null,
    val isClosed: Boolean = false,                  // la pantalla vuelve atrás y llama a onClosedHandled
    val isSessionExpired: Boolean = false,
)

/** Pago de la reserva (spec app 003). [now] entra por constructor para probar la cuenta atrás sin esperar. */
class PaymentViewModel(
    private val checkout: Checkout?,
    private val repository: BookingRepository,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        PaymentUiState(checkout, phase = if (checkout == null) PaymentPhase.UNAVAILABLE else PaymentPhase.READY)
    )
    val uiState: StateFlow<PaymentUiState> = _uiState.asStateFlow()

    init {
        if (checkout != null) startCountdown(Instant.parse(checkout.booking.expiresAt))
    }

    /** Cada segundo se vuelve a restar de la hora actual, así es correcta al volver de segundo plano. */
    private fun startCountdown(expiresAt: Instant) = viewModelScope.launch {
        while (true) {
            val millis = Duration.between(now(), expiresAt).toMillis().coerceAtLeast(0)
            // Se redondea hacia arriba para no mostrar 0:00 cuando aún queda algo
            val seconds = (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
            _uiState.update { it.copy(remainingSeconds = seconds) }
            if (seconds == 0L) break
            delay(MILLIS_PER_SECOND)
        }
        _uiState.update { it.expiredIfDue() }
    }

    /**
     * Caduca solo si no hay nada en el aire: con un pago en curso manda el servidor, y tras un
     * fallo se puede reintentar porque el primer intento pudo llegar (escenario 5).
     */
    private fun PaymentUiState.expiredIfDue() =
        if (remainingSeconds == 0L && phase == PaymentPhase.READY && notice == null) {
            copy(phase = PaymentPhase.EXPIRED)
        } else this

    fun pay() {
        if (_uiState.value.phase != PaymentPhase.READY) return      // doble pulsación (escenario 6)
        _uiState.update { it.copy(phase = PaymentPhase.PAYING) }
        viewModelScope.launch { sendPayment() }
    }

    private suspend fun sendPayment() {
        val bookingId = checkout?.booking?.id ?: return
        when (val result = repository.pay(bookingId)) {
            is BookingResult.Success -> _uiState.update {
                it.copy(phase = PaymentPhase.PAID, purchase = result.data, notice = null)
            }
            is BookingResult.Failed -> _uiState.update {
                when {
                    result.error.isProblem(ProblemTypes.UNAUTHENTICATED) -> it.copy(isSessionExpired = true)
                    result.error.isProblem(ProblemTypes.BOOKING_EXPIRED) -> it.copy(phase = PaymentPhase.EXPIRED)
                    result.error.isProblem(ProblemTypes.NOT_FOUND) -> it.copy(phase = PaymentPhase.UNAVAILABLE)
                    else -> it.copy(phase = PaymentPhase.READY, notice = result.error.toNotice())
                }
            }
        }
    }

    /** Volver atrás: cancela la reserva para que sus asientos vuelvan a verse libres (escenario 7). */
    fun cancel() {
        val bookingId = checkout?.booking?.id
        when (_uiState.value.phase) {
            PaymentPhase.PAYING, PaymentPhase.CANCELLING, PaymentPhase.PAID -> return
            PaymentPhase.EXPIRED, PaymentPhase.UNAVAILABLE -> _uiState.update { it.copy(isClosed = true) }
            PaymentPhase.READY -> {
                if (bookingId == null) return
                _uiState.update { it.copy(phase = PaymentPhase.CANCELLING) }
                viewModelScope.launch { sendCancellation(bookingId) }
            }
        }
    }

    private suspend fun sendCancellation(bookingId: String) {
        val error = (repository.cancel(bookingId) as? BookingResult.Failed)?.error
        when {
            // Un pago anterior sí llegó: se pide otra vez para recuperar la compra y mostrarla
            error?.isProblem(ProblemTypes.BOOKING_ALREADY_PAID) == true -> {
                _uiState.update { it.copy(phase = PaymentPhase.PAYING) }
                sendPayment()
            }
            error?.isProblem(ProblemTypes.UNAUTHENTICATED) == true -> _uiState.update { it.copy(isSessionExpired = true) }
            // Con éxito o sin red se vuelve igual: si no se canceló, el servidor la libera al caducar
            else -> _uiState.update { it.copy(isClosed = true) }
        }
    }

    fun onClosedHandled() = _uiState.update { it.copy(isClosed = false) }

    companion object {
        fun factory(bookingId: String) = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                val checkout = application.container.checkoutStore.checkout?.takeIf { it.booking.id == bookingId }
                PaymentViewModel(checkout, application.container.bookingRepository)
            }
        }
    }
}

private fun ApiError.isProblem(problemType: String) = this is ApiError.Problem && type == problemType

private fun ApiError.toNotice() = if (this is ApiError.Network) PaymentNotice.NETWORK else PaymentNotice.UNEXPECTED
