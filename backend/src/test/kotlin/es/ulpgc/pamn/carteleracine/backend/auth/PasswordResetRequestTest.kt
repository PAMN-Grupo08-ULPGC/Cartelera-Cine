package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.NEW_PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.deactivate
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.login
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.requestReset
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.TEST_PASSWORD_RESET_URL
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.resetCode
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Escenarios 1, 2, 7, 8 y 11 de la spec 005: pedir el correo de recuperación (RF-15). */
class PasswordResetRequestTest {

    private val emails = RecordingEmailSender()

    @Test
    fun `a registered account receives a link valid for 30 minutes`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()   // crea las tablas antes de insertar cuentas directamente
            val email = createAccount(name = "Ana")

            val response = requestReset("  ${email.uppercase()} ")   // mismo correo con espacios y mayúsculas

            assertEquals(HttpStatusCode.Accepted, response.status)
            assertEquals("", response.bodyAsText())
            val message = emails.next()
            assertEquals(email, message.to)
            assertContains(message.body, "Hola, Ana:")
            val code = message.resetCode()
            assertContains(message.body, "$TEST_PASSWORD_RESET_URL?token=$code")
            // Solo se guarda la huella del código, con la hora del reloj y 30 minutos de validez
            val fingerprint = SessionTokens.fingerprintOf(code)
            assertEquals("true", TestDatabase.queryOne(TestDatabase.url,
                "SELECT (created_at = '${clock.instant()}'::timestamptz " +
                    "AND expires_at = created_at + interval '30 minutes' AND used_at IS NULL)::text " +
                    "FROM password_reset_tokens WHERE token_hash = '$fingerprint'"))
            assertEquals("0", TestDatabase.queryOne(TestDatabase.url,
                "SELECT count(*) FROM password_reset_tokens WHERE token_hash = '$code'"))
        }
    }

    /** Como la cola trabaja en orden, si el siguiente correo es el de la cuenta que existe, el anterior no salió. */
    @Test
    fun `an unknown email gets the same answer and no email`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val registered = createAccount()

        val unknown = requestReset("nadie-${System.nanoTime()}@correo.es")
        val known = requestReset(registered)

        assertEquals(known.status, unknown.status)
        assertEquals(known.bodyAsText(), unknown.bodyAsText())
        assertEquals(known.headers["Content-Type"], unknown.headers["Content-Type"])
        assertEquals(registered, emails.next().to)
        assertTrue(emails.isEmpty)
    }

    @Test
    fun `a malformed email is rejected without sending anything`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val response = requestReset("ana@correo")

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertContains(response.bodyAsText(), ProblemTypes.VALIDATION_FAILED)
        assertContains(response.bodyAsText(), "\"email\"")
        assertTrue(emails.isEmpty)
    }

    @Test
    fun `a deactivated account gets the same answer and no email`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val deactivated = createAccount(Role.WORKER).also(::deactivate)
        val active = createAccount()

        assertEquals(HttpStatusCode.Accepted, requestReset(deactivated).status)
        requestReset(active)

        assertEquals(active, emails.next().to)
        assertTrue(emails.isEmpty)
    }

    @Test
    fun `a worker without a password yet receives the email and sets the first one`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val worker = createAccount(Role.WORKER, password = null, name = "Luis")

        assertEquals(HttpStatusCode.Accepted, requestReset(worker).status)

        val message = emails.next()
        assertEquals(worker, message.to)
        assertContains(message.body, "Hola, Luis:")
        assertEquals(HttpStatusCode.NoContent, resetPassword(message.resetCode(), NEW_PASSWORD).status)
        assertEquals(HttpStatusCode.OK, login(worker, NEW_PASSWORD).status)
    }
}
