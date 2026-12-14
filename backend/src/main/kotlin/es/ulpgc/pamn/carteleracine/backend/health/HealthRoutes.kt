package es.ulpgc.pamn.carteleracine.backend.health

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.errors.ApiException
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory
import java.sql.SQLException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val STATUS_UP = "UP"
private val DATABASE_CHECK_TIMEOUT = 2.seconds
private val logger = LoggerFactory.getLogger("HealthRoutes")

// Las comprobaciones van aparte: si una se queda colgada, no arrastra a la aplicación
private val databaseChecks = CoroutineScope(SupervisorJob() + Dispatchers.IO)

@Serializable
data class HealthResponse(val status: String)

/** 200 solo si la base de datos contesta en 2 s; si no, 503 service-unavailable (INF-13). */
fun Route.healthRoutes(database: Database) {
    get("/health") {
        if (!database.answersWithin(DATABASE_CHECK_TIMEOUT)) {
            logger.warn("La base de datos no ha contestado en $DATABASE_CHECK_TIMEOUT: /health responde 503")
            throw ApiException(HttpStatusCode.ServiceUnavailable, ProblemTypes.SERVICE_UNAVAILABLE, "Service unavailable")
        }
        call.respond(HealthResponse(status = STATUS_UP))
    }
}

/**
 * JDBC bloquea el hilo y no se puede cancelar: la consulta se lanza aparte y solo se espera [timeout].
 * Si no contesta, sigue en segundo plano y devuelve su conexión al pool cuando la base de datos vuelve.
 */
private suspend fun Database.answersWithin(timeout: Duration): Boolean {
    val check = databaseChecks.async { dbQuery { exec("SELECT 1") { it.next() } } }
    return try {
        withTimeoutOrNull(timeout) { check.await() } == true
    } catch (e: SQLException) {                    // conexión rechazada o pool sin conexiones
        false
    }
}
