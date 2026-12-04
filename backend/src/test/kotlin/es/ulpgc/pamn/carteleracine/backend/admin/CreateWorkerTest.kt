package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.SessionTokens
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.sessionFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.NEW_PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.login
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.TEST_PASSWORD_RESET_URL
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.accountsWithEmail
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.createWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.getWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.json
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.text
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.uniqueEmail
import es.ulpgc.pamn.carteleracine.backend.support.resetCode
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import java.time.temporal.ChronoUnit
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Escenarios 1, 2, 3 y 4 (alta) de la spec 006: dar de alta trabajadores (HU-02, RF-16). */
class CreateWorkerTest {

    private val emails = RecordingEmailSender()

    @Test
    fun `the admin creates a worker who receives a welcome email`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()   // crea las tablas antes de insertar cuentas directamente
            val admin = sessionFor(Role.ADMIN, clock)
            val email = uniqueEmail("luis")

            val response = createWorker(admin, " Luis Pérez ", email.uppercase())

            assertEquals(HttpStatusCode.Created, response.status)
            val worker = response.json()
            assertEquals("Luis Pérez", worker.text("name"))
            assertEquals(email, worker.text("email"))
            assertEquals("true", worker.text("isActive"))
            assertEquals("false", worker.text("hasPassword"))
            assertEquals(clock.instant().truncatedTo(ChronoUnit.MILLIS).toString(), worker.text("createdAt"))
            assertEquals("WORKER", TestDatabase.queryOne(TestDatabase.url,
                "SELECT role FROM users WHERE id = '${worker.text("id")}' AND password_hash IS NULL"))

            val message = emails.next()
            assertEquals(email, message.to)
            assertContains(message.body, "Luis Pérez")
            val code = message.resetCode()
            assertContains(message.body, "$TEST_PASSWORD_RESET_URL?token=$code")
            // Solo se guarda la huella, con 30 minutos de validez desde el alta
            assertEquals("true", TestDatabase.queryOne(TestDatabase.url,
                "SELECT (created_at = '${clock.instant()}'::timestamptz " +
                    "AND expires_at = created_at + interval '30 minutes' AND used_at IS NULL)::text " +
                    "FROM password_reset_tokens WHERE token_hash = '${SessionTokens.fingerprintOf(code)}'"))
        }
    }

    @Test
    fun `the new worker sets a password with the email code and logs in`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val email = uniqueEmail()
            val id = createWorker(admin, "Luis", email).json().text("id")

            assertEquals(HttpStatusCode.NoContent, resetPassword(emails.next().resetCode()).status)

            val loginResponse = login(email, NEW_PASSWORD)
            assertEquals(HttpStatusCode.OK, loginResponse.status)
            assertContains(loginResponse.bodyAsText(), "\"role\":\"WORKER\"")
            assertEquals("true", getWorker(admin, id).json().text("hasPassword"))
        }
    }

    @Test
    fun `an email already used by a customer or a worker is rejected`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val customer = createAccount(Role.CUSTOMER)
            val worker = createAccount(Role.WORKER, password = null)

            for (taken in listOf(customer, worker)) {
                val response = createWorker(admin, "Otro", taken.uppercase())

                assertEquals(HttpStatusCode.Conflict, response.status)
                assertEquals("/problems/email-already-registered", response.json().text("type"))
                assertContains(response.bodyAsText(), "\"field\":\"email\"")
                assertEquals("1", accountsWithEmail(taken))
            }
            assertTrue(emails.isEmpty)
        }
    }

    @Test
    fun `invalid data is rejected without creating anything`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val email = uniqueEmail()
            val invalidBodies = mapOf(
                """{"name":"   ","email":"$email"}""" to "name",
                """{"name":"Luis","email":"luis@correo"}""" to "email",
                """{"name":"Luis","email":"$email","role":"ADMIN"}""" to "role",
            )

            for ((body, field) in invalidBodies) {
                val response = createWorker(admin, body)

                assertEquals(HttpStatusCode.BadRequest, response.status, body)
                assertContains(response.bodyAsText(), ProblemTypes.VALIDATION_FAILED)
                assertContains(response.bodyAsText(), "\"field\":\"$field\"")
            }
            assertEquals("0", accountsWithEmail(email))
            assertTrue(emails.isEmpty)
        }
    }
}
