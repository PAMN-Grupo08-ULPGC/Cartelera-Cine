package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.sessionFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.deactivate
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.login
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetCodeFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.createWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.deleteWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.getWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.idOfAccount
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.json
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.text
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.uniqueEmail
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.updateWorker
import es.ulpgc.pamn.carteleracine.backend.support.resetCode
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Escenarios 4 (PATCH), 6 y 8 y casos límite de la sección 5 de la spec 006 (RF-16). */
class UpdateWorkerTest {

    private val emails = RecordingEmailSender()

    @Test
    fun `changing the email of a worker without password sends a new welcome and voids the old link`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val id = createWorker(admin, "Luis", uniqueEmail("mal")).json().text("id")
            val oldCode = emails.next().resetCode()
            val newEmail = uniqueEmail("bien")

            val response = updateWorker(admin, id, """{"name":" Luis Pérez ","email":"${newEmail.uppercase()}"}""")

            assertEquals(HttpStatusCode.OK, response.status)
            val worker = response.json()
            assertEquals("Luis Pérez", worker.text("name"))
            assertEquals(newEmail, worker.text("email"))
            assertEquals(worker, getWorker(admin, id).json())
            val welcome = emails.next()
            assertEquals(newEmail, welcome.to)
            assertContains(welcome.body, "Luis Pérez")
            val newCode = welcome.resetCode()
            assertNotEquals(oldCode, newCode)
            assertEquals(HttpStatusCode.Gone, resetPassword(oldCode).status)
            assertEquals(HttpStatusCode.NoContent, resetPassword(newCode).status)
        }
    }

    /** Decisión 3: con contraseña sigue entrando con ella; los enlaces pendientes iban a la dirección anterior. */
    @Test
    fun `changing the email of a worker with a password sends nothing and voids pending links`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val email = createAccount(Role.WORKER)
            val id = idOfAccount(email)
            val pendingCode = resetCodeFor(email, emails)
            val newEmail = uniqueEmail()

            val response = updateWorker(admin, id, """{"email":"$newEmail"}""")

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("true", response.json().text("hasPassword"))
            assertEquals("0", unusedCodesOf(id))
            assertEquals(HttpStatusCode.Gone, resetPassword(pendingCode).status)
            assertEquals(HttpStatusCode.OK, login(newEmail, PASSWORD).status)
            assertTrue(emails.isEmpty)
        }
    }

    /** Decisión 7: un código para una cuenta de baja serviría si se reactiva antes de 30 minutos. */
    @Test
    fun `changing the email of a deactivated worker without password sends no welcome`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val id = createWorker(admin, "Luis", uniqueEmail()).json().text("id")
            emails.next()
            deleteWorker(admin, id)

            val response = updateWorker(admin, id, """{"email":"${uniqueEmail()}"}""")

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("false", response.json().text("isActive"))
            assertEquals("0", unusedCodesOf(id))
            assertTrue(emails.isEmpty)
        }
    }

    @Test
    fun `changing the email to one already used is a conflict and changes nothing`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val email = uniqueEmail()
            val id = createWorker(admin, "Luis", email).json().text("id")
            val code = emails.next().resetCode()
            val taken = createAccount(Role.CUSTOMER)

            val response = updateWorker(admin, id, """{"name":"Otro","email":"$taken"}""")

            assertEquals(HttpStatusCode.Conflict, response.status)
            assertContains(response.bodyAsText(), "\"field\":\"email\"")
            val unchanged = getWorker(admin, id).json()
            assertEquals("Luis", unchanged.text("name"))
            assertEquals(email, unchanged.text("email"))
            assertTrue(emails.isEmpty)
            assertEquals(HttpStatusCode.NoContent, resetPassword(code).status)   // el enlace de alta sigue valiendo
        }
    }

    @Test
    fun `the same email in other case and a name change keep the link and send nothing`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val email = uniqueEmail()
            val id = createWorker(admin, "Luis", email).json().text("id")
            val code = emails.next().resetCode()

            val response = updateWorker(admin, id, """{"name":"Luis Pérez","email":"${email.uppercase()}","isActive":null}""")

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(email, response.json().text("email"))
            assertTrue(emails.isEmpty)
            assertEquals(HttpStatusCode.NoContent, resetPassword(code).status)
        }
    }

    private fun unusedCodesOf(id: String) = TestDatabase.queryOne(TestDatabase.url,
        "SELECT count(*) FROM password_reset_tokens WHERE user_id = '$id' AND used_at IS NULL")

    @Test
    fun `a deactivated worker is reactivated and can log in again`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val email = createAccount(Role.WORKER).also(::deactivate)
            val id = idOfAccount(email)
            assertEquals(HttpStatusCode.Unauthorized, login(email, PASSWORD).status)

            val response = updateWorker(admin, id, """{"isActive":true}""")

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals("true", response.json().text("isActive"))
            assertEquals(HttpStatusCode.OK, login(email, PASSWORD).status)
            // Reactivar una cuenta activa: 200 sin cambios
            assertEquals(response.json(), updateWorker(admin, id, """{"isActive":true}""").json())
        }
    }

    @Test
    fun `an empty body or isActive false is rejected without changes`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val id = createWorker(admin, "Luis", uniqueEmail()).json().text("id")
            emails.next()
            val before = getWorker(admin, id).json()
            val invalidBodies = mapOf(
                "{}" to "body",
                """{"name":null,"email":null,"isActive":null}""" to "body",
                """{"isActive":false}""" to "isActive",
                """{"name":"  "}""" to "name",
                """{"email":"luis@correo"}""" to "email",
            )

            for ((body, field) in invalidBodies) {
                val response = updateWorker(admin, id, body)

                assertEquals(HttpStatusCode.BadRequest, response.status, body)
                assertContains(response.bodyAsText(), ProblemTypes.VALIDATION_FAILED)
                assertContains(response.bodyAsText(), "\"field\":\"$field\"")
            }
            assertEquals(before, getWorker(admin, id).json())
            assertTrue(emails.isEmpty)
        }
    }

    @Test
    fun `only workers can be modified`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val customer = createAccount(Role.CUSTOMER, name = "Ana")

            for (id in listOf(idOfAccount(customer), UUID.randomUUID().toString(), "no-es-uuid")) {
                assertEquals(HttpStatusCode.NotFound, updateWorker(admin, id, """{"name":"Cambiado"}""").status, id)
            }
            assertEquals(HttpStatusCode.OK, login(customer, PASSWORD).status)   // el cliente sigue igual
        }
    }
}
