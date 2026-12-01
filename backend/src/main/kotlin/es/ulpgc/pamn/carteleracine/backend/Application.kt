package es.ulpgc.pamn.carteleracine.backend

import es.ulpgc.pamn.carteleracine.backend.health.healthRoutes
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

const val API_PREFIX = "/api/v1"

fun Application.module() {
    install(ContentNegotiation) {
        json()   // las respuestas y peticiones van en JSON
    }
    routing {
        route(API_PREFIX) {
            healthRoutes()
        }
    }
}
