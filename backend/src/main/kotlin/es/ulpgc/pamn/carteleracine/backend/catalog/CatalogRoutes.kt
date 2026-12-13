package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.authorizedFor
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Catálogo: las listas son públicas y el detalle exige cliente (contrato /cinemas). */
fun Route.catalogRoutes(catalog: CatalogService) {
    get("/cinemas") { call.respond(catalog.cinemas()) }
    get("/cinemas/{cinemaId}/movies") {
        call.respond(catalog.billboard(call.parameters["cinemaId"]!!))
    }
    authorizedFor(Role.CUSTOMER) {
        get("/cinemas/{cinemaId}/movies/{movieId}") {
            call.respond(
                catalog.detail(call.parameters["cinemaId"]!!, call.parameters["movieId"]!!),
            )
        }
    }
}
