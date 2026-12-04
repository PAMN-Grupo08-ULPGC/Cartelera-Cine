package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.login
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetCodeFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.failedTransactionAttempts
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals

/** Escenario 9 de la spec 005: el mismo código usado dos veces a la vez cambia la contraseña una sola vez. */
class ConcurrentPasswordResetTest {

    @Test
    fun `two changes with the same code at once succeed only once`() {
        val emails = RecordingEmailSender()
        val failedAttempts = failedTransactionAttempts {
            testApp(databasePoolSize = POOL_SIZE, emailSender = emails) {
                startApplication()   // crea las tablas antes de insertar cuentas directamente
                repeat(ROUNDS) { round ->
                    val email = createAccount()
                    val code = resetCodeFor(email, emails)
                    val passwords = listOf("primera-contrasena-$round", "segunda-contrasena-$round")

                    val statuses = coroutineScope {
                        passwords.map { password -> async { resetPassword(code, password).status } }.awaitAll()
                    }

                    assertEquals(setOf(HttpStatusCode.NoContent, HttpStatusCode.Gone), statuses.toSet(), "ronda $round")
                    val winner = passwords[statuses.indexOf(HttpStatusCode.NoContent)]
                    val loser = passwords[statuses.indexOf(HttpStatusCode.Gone)]
                    assertEquals(HttpStatusCode.OK, login(email, winner).status)
                    assertEquals(HttpStatusCode.Unauthorized, login(email, loser).status)
                }
            }
        }
        assertEquals(emptyList(), failedAttempts)   // ni excepciones SQL ni reintentos de Exposed
    }

    /**
     * Observación N1 de la validación: el inicio de sesión verifica la contraseña fuera de la transacción. Aunque
     * coincida con el cambio, ninguna sesión abierta con la contraseña anterior puede sobrevivir a él.
     */
    @Test
    fun `a login with the old password at the same time as the change never keeps a session`() {
        val emails = RecordingEmailSender()
        val failedAttempts = failedTransactionAttempts {
            testApp(databasePoolSize = POOL_SIZE, emailSender = emails) {
                startApplication()   // crea las tablas antes de insertar cuentas directamente
                repeat(ROUNDS) { round ->
                    val email = createAccount()
                    val code = resetCodeFor(email, emails)

                    val (resetStatus, loginStatus) = coroutineScope {
                        val reset = async { resetPassword(code).status }
                        val oldLogin = async { login(email, PASSWORD).status }
                        reset.await() to oldLogin.await()
                    }

                    assertEquals(HttpStatusCode.NoContent, resetStatus, "ronda $round")
                    val sessions = TestDatabase.queryOne(TestDatabase.url,
                        "SELECT count(*) FROM sessions s JOIN users u ON u.id = s.user_id WHERE u.email = '$email'")
                    assertEquals("0", sessions, "ronda $round: el inicio de sesión respondió $loginStatus")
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
