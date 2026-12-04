package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.SessionTokens
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.sessionFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.login
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetCodeFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.deleteWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.getWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.idOfAccount
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.json
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.listWorkers
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.text
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

/** Escenario 7 de la spec 006 (CP-15): dar de baja un trabajador (RF-16). */
class DeactivateWorkerTest {

    private val emails = RecordingEmailSender()

    @Test
    fun `a deactivated worker loses its sessions and cannot log in`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val email = createAccount(Role.WORKER)
            val id = idOfAccount(email)
            val sessions = List(2) { login(email, PASSWORD).json().text("token") }
            val pendingCode = resetCodeFor(email, emails)   // un enlace de recuperación pendiente

            // Dos veces: la baja es idempotente
            repeat(2) { assertEquals(HttpStatusCode.NoContent, deleteWorker(admin, id).status) }

            for (token in sessions) {
                assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/me") { bearerAuth(token) }.status)
            }
            assertEquals(HttpStatusCode.Unauthorized, login(email, PASSWORD).status)
            assertEquals("0", TestDatabase.queryOne(TestDatabase.url,
                "SELECT count(*) FROM password_reset_tokens WHERE user_id = '$id' AND used_at IS NULL"))
            assertEquals(HttpStatusCode.Gone, resetPassword(pendingCode).status)
            val listed = Json.parseToJsonElement(listWorkers(admin).bodyAsText()).jsonArray
                .map { it.jsonObject }.single { it.text("id") == id }
            assertEquals("false", listed.text("isActive"))
            assertEquals("false", getWorker(admin, id).json().text("isActive"))
        }
    }

    @Test
    fun `the admin, a customer or an unknown id cannot be deactivated here`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val adminId = TestDatabase.queryOne(TestDatabase.url,
                "SELECT user_id FROM sessions WHERE token_hash = '${SessionTokens.fingerprintOf(admin)}'")
            val customer = createAccount(Role.CUSTOMER)
            val customerCode = resetCodeFor(customer, emails)

            for (id in listOf(adminId, idOfAccount(customer), UUID.randomUUID().toString(), "no-es-uuid")) {
                assertEquals(HttpStatusCode.NotFound, deleteWorker(admin, id).status, id)
            }
            // Nada cambió: el administrador sigue con sesión y el cliente conserva su enlace y su cuenta
            assertEquals(HttpStatusCode.OK, client.get("/api/v1/me") { bearerAuth(admin) }.status)
            assertEquals(HttpStatusCode.NoContent, resetPassword(customerCode).status)
        }
    }
}
