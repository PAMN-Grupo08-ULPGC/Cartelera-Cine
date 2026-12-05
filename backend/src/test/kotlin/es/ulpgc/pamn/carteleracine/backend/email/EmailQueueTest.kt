package es.ulpgc.pamn.carteleracine.backend.email

import es.ulpgc.pamn.carteleracine.backend.support.captureLogs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** La cola de correos (spec 005, plan sección 3): orden, fallos sin datos personales y tamaño máximo. */
class EmailQueueTest {

    @Test
    fun `processes in order and a failure does not stop the next ones nor log personal data`() {
        val processed = mutableListOf<String>()
        val lastDone = CompletableDeferred<Unit>()
        val events = captureLogs("EmailQueue") {
            runBlocking {
                val queue = EmailQueue<String>(this) { item ->
                    if (item == "falla") error("Invalid Addresses: ana@correo.es")   // como un fallo SMTP
                    processed += item
                    if (item == "tercero") lastDone.complete(Unit)
                }
                listOf("primero", "falla", "tercero").forEach(queue::offer)
                withTimeout(5.seconds) { lastDone.await() }
                queue.job.cancelAndJoin()
            }
        }

        assertEquals(listOf("primero", "tercero"), processed)
        val logged = events.joinToString("\n") { it.formattedMessage }
        assertTrue("IllegalStateException" in logged, logged)
        assertFalse("ana@correo.es" in logged)
    }

    @Test
    fun `what does not fit in the queue is discarded with a warning`() {
        val processed = mutableListOf<Int>()
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val events = captureLogs("EmailQueue") {
            runBlocking {
                val queue = EmailQueue<Int>(this, capacity = 1) { item ->
                    started.complete(Unit)
                    gate.await()                 // la tarea se queda ocupada con el primero
                    processed += item
                }
                queue.offer(1)
                withTimeout(5.seconds) { started.await() }
                queue.offer(2)                   // ocupa el único hueco
                queue.offer(3)                   // no cabe: se descarta
                gate.complete(Unit)
                while (processed.size < 2) kotlinx.coroutines.yield()
                queue.job.cancelAndJoin()
            }
        }

        assertEquals(listOf(1, 2), processed)
        assertTrue(events.any { "se descarta" in it.formattedMessage })
    }
}
