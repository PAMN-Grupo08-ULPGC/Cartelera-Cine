package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.errors.ApiException
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.AuthScheme
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.server.application.Application
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.AuthenticationChecked
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.bearer
import io.ktor.server.auth.principal
import io.ktor.server.routing.Route

private const val SESSION_AUTH = "session"
private val BEARER_HEADER = Regex("""^Bearer (\S+)$""", RegexOption.IGNORE_CASE)   // un espacio, nada más

/** Proveedor Bearer: busca el token en sessions; el usuario de la petición es un UserPrincipal (INF-06). */
fun Application.configureAuthentication(sessions: SessionRepository) {
    install(Authentication) {
        bearer(SESSION_AUTH) {
            // Lectura estricta: "Basic …", "Bearer" sin token o espacios de más → sin credenciales → 401
            authHeader { call ->
                call.request.headers[HttpHeaders.Authorization]
                    ?.let(BEARER_HEADER::matchEntire)
                    ?.let { HttpAuthHeader.Single(AuthScheme.Bearer, it.groupValues[1]) }
            }
            authenticate { credential -> sessions.findUserByToken(credential.token) }
        }
    }
}

private class RoleAuthorizationConfig {
    var allowedRoles: Set<Role> = emptySet()
}

private val RoleAuthorization = createRouteScopedPlugin("RoleAuthorization", ::RoleAuthorizationConfig) {
    val allowedRoles = pluginConfig.allowedRoles
    on(AuthenticationChecked) { call ->
        val user = call.principal<UserPrincipal>() ?: return@on   // sin usuario ya se respondió el 401
        if (user.role !in allowedRoles) throw ApiException(HttpStatusCode.Forbidden, ProblemTypes.FORBIDDEN, "Forbidden")
    }
}

/** Rutas que solo pueden usar [roles]: cualquier otro rol recibe 403 y la operación no se ejecuta (INF-07). */
fun Route.authorizedFor(vararg roles: Role, build: Route.() -> Unit): Route = authenticate(SESSION_AUTH) {
    install(RoleAuthorization) { allowedRoles = roles.toSet() }
    build()
}
