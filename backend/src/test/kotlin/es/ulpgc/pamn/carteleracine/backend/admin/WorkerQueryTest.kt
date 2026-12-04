package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.sessionFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.deactivate
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.getWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.idOfAccount
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.json
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.listWorkers
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.newWorker
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.text
import es.ulpgc.pamn.carteleracine.backend.support.WorkerFixtures.uniqueEmail
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Escenario 5 de la spec 006: lista y consulta de trabajadores (RF-16). */
class WorkerQueryTest {

    @Test
    fun `the list has every worker and nobody else, ordered by name and email`() {
        val clock = TestClock()
        testApp(clock) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val zoe = newWorker(admin, "Zoe Zamora", uniqueEmail("a"))
            val anaB = newWorker(admin, "Ana Abril", uniqueEmail("b"))
            val anaA = newWorker(admin, "Ana Abril", uniqueEmail("a"))   // mismo nombre: desempata el correo
            val deactivatedEmail = createAccount(Role.WORKER, password = null, name = "Marta Mora").also(::deactivate)
            val customer = createAccount(Role.CUSTOMER)

            val response = listWorkers(admin)

            assertEquals(HttpStatusCode.OK, response.status)
            val workers = Json.parseToJsonElement(response.bodyAsText()).jsonArray.map { it.jsonObject }
            val ids = workers.map { it.text("id") }
            val deactivated = idOfAccount(deactivatedEmail)
            // La base de datos es compartida: se comprueba el orden relativo de las cuentas de este test
            assertEquals(listOf(anaA, anaB, deactivated, zoe), ids.filter { it in setOf(zoe, anaA, anaB, deactivated) })
            assertEquals("false", workers.single { it.text("id") == deactivated }.text("isActive"))
            assertFalse(idOfAccount(customer) in ids)
            assertEquals("0", TestDatabase.queryOne(TestDatabase.url,
                "SELECT count(*) FROM users WHERE role <> 'WORKER' AND id::text IN (${ids.joinToString { "'$it'" }})"))
        }
    }

    @Test
    fun `a worker is read by id, and any other id is not found`() {
        val clock = TestClock()
        testApp(clock) {
            startApplication()
            val admin = sessionFor(Role.ADMIN, clock)
            val id = newWorker(admin, "Luis")

            val response = getWorker(admin, id)

            assertEquals(HttpStatusCode.OK, response.status)
            val fromList = Json.parseToJsonElement(listWorkers(admin).bodyAsText()).jsonArray
                .map { it.jsonObject }.single { it.text("id") == id }
            assertEquals(fromList, response.json())
            for (otherId in listOf(idOfAccount(createAccount(Role.CUSTOMER)), UUID.randomUUID().toString(), "no-es-uuid")) {
                val notFound = getWorker(admin, otherId)
                assertEquals(HttpStatusCode.NotFound, notFound.status, otherId)
                assertEquals("/problems/not-found", notFound.json().text("type"))
            }
        }
    }
}
