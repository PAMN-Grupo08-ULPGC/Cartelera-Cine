package es.ulpgc.pamn.carteleracine.backend.email

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("EmailQueue")

/** Lo que no cabe en la cola se descarta (plan, sección 3): una avalancha no llena la memoria. */
const val EMAIL_QUEUE_CAPACITY = 100

/** Trabajo de correo que no hace esperar a la respuesta (spec 005): una única tarea lo hace en orden. */
class EmailQueue<T>(scope: CoroutineScope, capacity: Int = EMAIL_QUEUE_CAPACITY, handle: suspend (T) -> Unit) {
    private val pending = Channel<T>(capacity)

    val job: Job = scope.launch {
        for (item in pending) {
            try {
                handle(item)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Solo el tipo: el mensaje de un fallo SMTP puede llevar la dirección del destinatario (RNF-05)
                logger.error("No se pudo procesar un correo pendiente: {}", error.javaClass.simpleName)
            }
        }
    }

    /** Encola sin esperar. Si la cola está llena, se descarta y se avisa en el registro. */
    fun offer(item: T) {
        if (pending.trySend(item).isFailure) logger.warn("Cola de correo llena: se descarta una petición")
    }
}
