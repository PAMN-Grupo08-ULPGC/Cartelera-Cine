package es.ulpgc.pamn.carteleracine.backend.support

import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

/** Peticiones del panel de administración (spec 006). Cada test usa sus propios correos. */
object WorkerFixtures {
    const val WORKERS = "/api/v1/admin/workers"

    fun uniqueEmail(prefix: String = "trabajador") = "$prefix-${UUID.randomUUID()}@correo.es"

    suspend fun ApplicationTestBuilder.createWorker(token: String, body: String): HttpResponse =
        client.post(WORKERS) { bearerAuth(token); contentType(ContentType.Application.Json); setBody(body) }

    suspend fun ApplicationTestBuilder.createWorker(token: String, name: String, email: String): HttpResponse =
        createWorker(token, """{"name":"$name","email":"$email"}""")

    /** Da de alta un trabajador y devuelve su id. */
    suspend fun ApplicationTestBuilder.newWorker(token: String, name: String = "Luis", email: String = uniqueEmail()) =
        createWorker(token, name, email).json().text("id")

    suspend fun ApplicationTestBuilder.listWorkers(token: String): HttpResponse =
        client.get(WORKERS) { bearerAuth(token) }

    suspend fun ApplicationTestBuilder.getWorker(token: String, id: String): HttpResponse =
        client.get("$WORKERS/$id") { bearerAuth(token) }

    suspend fun ApplicationTestBuilder.updateWorker(token: String, id: String, body: String): HttpResponse =
        client.patch("$WORKERS/$id") { bearerAuth(token); contentType(ContentType.Application.Json); setBody(body) }

    suspend fun ApplicationTestBuilder.deleteWorker(token: String, id: String): HttpResponse =
        client.delete("$WORKERS/$id") { bearerAuth(token) }

    suspend fun HttpResponse.json(): JsonObject = Json.parseToJsonElement(bodyAsText()).jsonObject

    suspend fun HttpResponse.jsonList(): List<JsonObject> =
        Json.parseToJsonElement(bodyAsText()).jsonArray.map { it.jsonObject }

    fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content

    /** Cuentas con ese correo, sin distinguir mayúsculas. */
    fun accountsWithEmail(email: String): String =
        TestDatabase.queryOne(TestDatabase.url, "SELECT count(*) FROM users WHERE lower(email) = lower('$email')")

    fun idOfAccount(email: String): String =
        TestDatabase.queryOne(TestDatabase.url, "SELECT id FROM users WHERE email = '$email'")
}
