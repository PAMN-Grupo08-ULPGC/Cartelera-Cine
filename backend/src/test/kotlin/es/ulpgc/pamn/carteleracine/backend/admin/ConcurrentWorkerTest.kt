package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.sessionFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.NEW_PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.login
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetCodeFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.accountsWithEmail
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.createWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.deleteWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.idOfAccount
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.uniqueEmail
import es.ulpgc.pamn.carteleracine.backend.support.failedTransactionAttempts
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Escenarios 10 y 11 de la spec 006: altas y bajas a la vez, sin excepciones SQL ni reintentos de Exposed. */
class ConcurrentWorkerTest {

    @Test
    fun `two creations with the same email at once create one account and send one email`() {
        val clock = TestClock()
        val emails = RecordingEmailSender()
        val failedAttempts = failedTransactionAttempts {
            testApp(clock, databasePoolSize = POOL_SIZE, emailSender = emails) {
                startApplication()
                val admin = sessionFor(Role.ADMIN, clock)
                repeat(ROUNDS) { round ->
                    val email = uniqueEmail()

                    val statuses = coroutineScope {
                        listOf("Luis", "Lucía").map { name -> async { createWorker(admin, name, email).status } }.awaitAll()
                    }

                    assertEquals(setOf(HttpStatusCode.Created, HttpStatusCode.Conflict), statuses.toSet(), "ronda $round")
                    assertEquals("1", accountsWithEmail(email), "ronda $round")
                    // La cola envía en orden: un segundo correo de esta ronda saldría antes que el de la siguiente
                    assertEquals(email, emails.next().to, "ronda $round")
                }
                assertTrue(emails.isEmpty)
            }
        }
        assertEquals(emptyList(), failedAttempts)
    }

    /**
     * La baja borra los códigos antes de tocar users, como el cambio de contraseña, que bloquea su código y luego la
     * cuenta: con el orden contrario, las dos transacciones se esperarían en ciclo (plan, sección 3). El cambio calcula
     * Argon2 antes de abrir su transacción, así que coincidir dentro es poco frecuente: la prueba de mutación necesitó
     * una pausa en la baja para que PostgreSQL detectara el bloqueo mutuo (tareas, T2.4).
     */
    @Test
    fun `deactivating while the worker sets the password always ends inactive and without sessions`() {
        val clock = TestClock()
        val emails = RecordingEmailSender()
        val failedAttempts = failedTransactionAttempts {
            testApp(clock, databasePoolSize = POOL_SIZE, emailSender = emails) {
                startApplication()
                val admin = sessionFor(Role.ADMIN, clock)
                repeat(ROUNDS) { round ->
                    val email = createAccount(Role.WORKER, password = null)
                    val id = idOfAccount(email)
                    val code = resetCodeFor(email, emails)

                    val (deleteStatus, resetStatus) = coroutineScope {
                        val delete = async { deleteWorker(admin, id).status }
                        val reset = async { resetPassword(code).status }
                        delete.await() to reset.await()
                    }

                    assertEquals(HttpStatusCode.NoContent, deleteStatus, "ronda $round")
                    assertTrue(resetStatus in setOf(HttpStatusCode.NoContent, HttpStatusCode.Gone), "ronda $round: $resetStatus")
                    assertEquals("false 0", TestDatabase.queryOne(TestDatabase.url,
                        "SELECT u.is_active || ' ' || (SELECT count(*) FROM sessions s WHERE s.user_id = u.id) " +
                            "FROM users u WHERE u.id = '$id'"), "ronda $round")
                    assertEquals(HttpStatusCode.Unauthorized, login(email, NEW_PASSWORD).status, "ronda $round")
                }
            }
        }
        assertEquals(emptyList(), failedAttempts)
    }

    private companion object {
        const val ROUNDS = 10
        const val POOL_SIZE = 10
    }
}
