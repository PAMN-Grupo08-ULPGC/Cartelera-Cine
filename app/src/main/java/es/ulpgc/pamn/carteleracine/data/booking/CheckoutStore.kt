package es.ulpgc.pamn.carteleracine.data.booking

import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking

/** La reserva que se está pagando, con lo que la pantalla de pago tiene que mostrar. */
data class Checkout(
    val booking: Booking,
    val movieTitle: String,
    val hallName: String,
    val startsAt: String,
)

/**
 * Guarda en memoria la reserva en curso: la ruta de pago solo lleva su id y el
 * contrato no permite consultarla (spec app 003).
 */
class CheckoutStore {
    var checkout: Checkout? = null
}
