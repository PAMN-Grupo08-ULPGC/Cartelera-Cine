package es.ulpgc.pamn.carteleracine.backend.support

import es.ulpgc.pamn.carteleracine.backend.tickets.TicketsTable
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Instant
import java.util.UUID

/** Lectura de lo que ha dejado una validación y cuentas del seed para los tests de la spec 003. */
object ValidationFixtures {
    private val database by lazy {
        Database.connect(TestDatabase.url, user = TestDatabase.user, password = TestDatabase.password)
    }

    const val WORKER_EMAIL = "trabajador@cartelera.test"
    const val WORKER_PASSWORD = "trabajador-de-prueba"
    const val CUSTOMER_EMAIL = "cliente@cartelera.test"
    const val CUSTOMER_PASSWORD = "cliente-de-prueba"

    data class Session(val userId: UUID, val token: String)

    suspend fun login(client: HttpClient, email: String, password: String): Session {
        val body = Json.parseToJsonElement(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"$email","password":"$password"}""")
            }.bodyAsText(),
        ).jsonObject
        return Session(
            UUID.fromString(body.getValue("user").jsonObject.getValue("id").jsonPrimitive.content),
            body.getValue("token").jsonPrimitive.content,
        )
    }

    suspend fun worker(client: HttpClient): Session = login(client, WORKER_EMAIL, WORKER_PASSWORD)

    fun ticketIdsOf(bookingId: UUID): List<UUID> = transaction(database) {
        TicketsTable.select(TicketsTable.id)
            .where { TicketsTable.bookingId eq bookingId }
            .map { it[TicketsTable.id] }
    }

    fun usedAtOf(ticketId: UUID): Instant? = transaction(database) {
        TicketsTable.select(TicketsTable.usedAt)
            .where { TicketsTable.id eq ticketId }
            .single()[TicketsTable.usedAt]
            ?.toInstant()
    }

    fun validatedByOf(ticketId: UUID): UUID? = transaction(database) {
        TicketsTable.select(TicketsTable.validatedBy)
            .where { TicketsTable.id eq ticketId }
            .single()[TicketsTable.validatedBy]
    }
}
