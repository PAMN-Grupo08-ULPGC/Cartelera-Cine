package es.ulpgc.pamn.carteleracine.backend

import es.ulpgc.pamn.carteleracine.backend.auth.SessionRepository
import es.ulpgc.pamn.carteleracine.backend.auth.configureAuthentication
import es.ulpgc.pamn.carteleracine.backend.auth.createInitialAdminIfMissing
import es.ulpgc.pamn.carteleracine.backend.config.toAppConfig
import es.ulpgc.pamn.carteleracine.backend.database.connectDatabase
import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.errors.configureErrorHandling
import es.ulpgc.pamn.carteleracine.backend.health.healthRoutes
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import java.time.Clock

const val API_PREFIX = "/api/v1"

/** Punto de entrada que llama EngineMain según application.yaml. */
fun Application.module() = configureApplication(Clock.systemUTC())

/** Monta el servidor en orden: configuración → base de datos → plugins → rutas (ADR-020). */
fun Application.configureApplication(clock: Clock) {
    val config = environment.config.toAppConfig()
    val database = connectDatabase(config.database, config.isSeedDataEnabled)
    createInitialAdminIfMissing(database, config.initialAdmin)   // después de Flyway: la tabla ya existe

    configureErrorHandling()             // antes que las rutas: así cubre todos los errores
    val sessions = SessionRepository(database, clock)
    configureAuthentication(sessions)
    install(ContentNegotiation) {
        json(AppJson)                    // el mismo JSON estricto en toda la API
    }
    routing {
        route(API_PREFIX) {
            healthRoutes(database)
        }
    }
}
