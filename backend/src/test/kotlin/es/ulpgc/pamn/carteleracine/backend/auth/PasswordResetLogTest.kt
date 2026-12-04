package es.ulpgc.pamn.carteleracine.backend.auth

import ch.qos.logback.classic.Logger
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.NEW_PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.requestReset
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.captureLogs
import es.ulpgc.pamn.carteleracine.backend.support.resetCode
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.http.HttpStatusCode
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
}
