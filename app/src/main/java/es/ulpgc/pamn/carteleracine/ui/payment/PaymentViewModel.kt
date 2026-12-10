package es.ulpgc.pamn.carteleracine.ui.payment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.booking.Checkout
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

private const val MILLIS_PER_SECOND = 1000L

enum class PaymentPhase { READY, EXPIRED, UNAVAILABLE }

data class PaymentUiState(
    val checkout: Checkout? = null,
    val remainingSeconds: Long = 0,
    val phase: PaymentPhase = PaymentPhase.READY,
)

/** Pago de la reserva (spec app 003). [now] entra por constructor para probar la cuenta atrás sin esperar. */
class PaymentViewModel(
    checkout: Checkout?,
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
        _uiState.update { it.copy(phase = PaymentPhase.EXPIRED) }
    }

    companion object {
        fun factory(bookingId: String) = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                val checkout = application.container.checkoutStore.checkout?.takeIf { it.booking.id == bookingId }
                PaymentViewModel(checkout)
            }
        }
    }
}
