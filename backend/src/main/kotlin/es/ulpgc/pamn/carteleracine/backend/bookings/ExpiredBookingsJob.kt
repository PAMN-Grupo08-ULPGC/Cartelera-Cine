package es.ulpgc.pamn.carteleracine.backend.bookings

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private val logger = LoggerFactory.getLogger("ExpiredBookingsJob")

/** Cada cuánto se liberan las reservas caducadas (RF-11: al menos una vez por minuto). */
val RELEASE_INTERVAL: Duration = 1.minutes

/**
 * RF-11: llama a [release] cada [interval] hasta que se cancela el ámbito (al parar el servidor).
 * Espera antes de la primera pasada; un fallo se registra y no detiene las siguientes.
 */
fun CoroutineScope.launchExpiredBookingsJob(interval: Duration, release: suspend () -> Int): Job = launch {
    while (isActive) {
        delay(interval)
        try {
            val released = release()
            if (released > 0) logger.info("Reservas caducadas liberadas: {}", released)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            logger.error("No se pudieron liberar las reservas caducadas", error)
        }
    }
}
