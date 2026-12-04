package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.authorizedFor
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route

/** Rutas del panel de administración (HU-02). Solo el administrador: sin sesión 401, con otro rol 403. */
fun Route.workerRoutes(workers: WorkerService) {
    authorizedFor(Role.ADMIN) {
        route("/admin/workers") {
            get { call.respond(workers.list()) }
            post { call.respond(HttpStatusCode.Created, workers.create(call.receive<CreateWorkerRequest>())) }
            route("/{workerId}") {
                get { call.respond(workers.get(call.workerId)) }
                patch { call.respond(workers.update(call.workerId, call.receive<UpdateWorkerRequest>())) }
                delete {
                    workers.deactivate(call.workerId)
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }
}

private val ApplicationCall.workerId: String get() = parameters["workerId"]!!
