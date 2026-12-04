package es.ulpgc.pamn.carteleracine.backend.auth

import ch.qos.logback.classic.Logger
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.NEW_PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.requestReset
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.email.EmailMessage
import es.ulpgc.pamn.carteleracine.backend.email.EmailSender
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.captureLogs
import es.ulpgc.pamn.carteleracine.backend.support.resetCode
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.http.HttpStatusCode
import jakarta.mail.MessagingException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Escenario 12 de la spec 005 (RNF-05): ni el código, ni la contraseña, ni el correo llegan al registro. */
class PasswordResetLogTest {

    @Test
    fun `the log never shows the code, the password or the email`() {
        val emails = RecordingEmailSender()   // como el envío real: no escribe el correo en el registro
        lateinit var email: String
        lateinit var code: String

        val events = captureLogs(Logger.ROOT_LOGGER_NAME) {
            testApp(emailSender = emails) {
                startApplication()   // crea las tablas antes de insertar cuentas directamente
                email = createAccount()
                assertEquals(HttpStatusCode.Accepted, requestReset(email).status)
                code = emails.next().resetCode()
                assertEquals(HttpStatusCode.NoContent, resetPassword(code, NEW_PASSWORD).status)
                assertEquals(HttpStatusCode.BadRequest, resetPassword(code, "corta").status)   // también los errores
            }
        }

        val logged = events.joinToString("\n") { event ->
            listOfNotNull(event.formattedMessage, event.throwableProxy?.message).joinToString(" ")
        }
        assertTrue("/api/v1/auth/password-resets" in logged, "el registro de peticiones sí está")
        for (secret in listOf(code, NEW_PASSWORD, email)) {
            assertFalse(secret in logged, "el registro no debe contener datos de la recuperación")
        }
    }

    /** Un fallo de Gmail puede traer la dirección en su mensaje (observación N4 de la validación): no llega al registro. */
    @Test
    fun `a failed delivery is logged without the email`() {
        val delivered = CompletableDeferred<EmailMessage>()
        var isFirst = true
        val failingOnce = EmailSender { message ->
            if (isFirst) {
                isFirst = false
                throw MessagingException("Invalid Addresses: ${message.to}")
            }
            delivered.complete(message)
        }
        lateinit var failed: String

        val events = captureLogs(Logger.ROOT_LOGGER_NAME) {
            testApp(emailSender = failingOnce) {
                startApplication()   // crea las tablas antes de insertar cuentas directamente
                failed = createAccount()
                requestReset(failed)
                requestReset(createAccount())
                // La cola trabaja en orden: cuando llega el segundo, el fallo del primero ya está en el registro
                withTimeout(5.seconds) { delivered.await() }
            }
        }

        val logged = events.joinToString("\n") { listOfNotNull(it.formattedMessage, it.throwableProxy?.message).joinToString(" ") }
        assertTrue("MessagingException" in logged, "el fallo se registra")
        assertFalse(failed in logged, "sin el correo del destinatario")
    }
}
