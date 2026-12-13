package es.ulpgc.pamn.carteleracine.ui.navigation

import es.ulpgc.pamn.carteleracine.data.remote.dto.Role

private val publicRoutes = setOf(
    AppRoute.CATALOG,
    AppRoute.LOGIN,
    AppRoute.REGISTER,
    AppRoute.PASSWORD_RESET,
    AppRoute.NEW_PASSWORD,
)

fun initialRouteFor(role: Role?): String =
    if (role == Role.WORKER) AppRoute.WORKER_SCAN else AppRoute.CATALOG

fun destinationAfterAuthentication(requestedRoute: String?, role: Role): String =
    if (
        role == Role.CUSTOMER &&
        requestedRoute != null &&
        hasPathArgument(requestedRoute, AppRoute.MOVIE_DETAIL)
    ) {
        requestedRoute
    } else {
        initialRouteFor(role)
    }

fun destinationAfterSessionChange(requestedRoute: String?, role: Role?): String =
    if (role == null) {
        AppRoute.LOGIN
    } else {
        destinationAfterAuthentication(requestedRoute, role)
    }

fun canShowCatalogLink(route: String, role: Role?): Boolean =
    canAccessRoute(route, role) ||
        (role == null && hasPathArgument(route, AppRoute.MOVIE_DETAIL))

/** Ruta del detalle que pide una notificación, solo si la sesión puede verla. */
fun ticketRouteFromNotification(ticketId: String?, role: Role?): String? =
    ticketId?.let { id -> AppRoute.ticketDetail(id).takeIf { canAccessRoute(it, role) } }

fun canAccessRoute(route: String, role: Role?): Boolean {
    if (route in publicRoutes) return true

    return when {
        route == AppRoute.PROFILE ->
            role == Role.CUSTOMER || role == Role.WORKER

        route == AppRoute.WORKER_SCAN ||
            route == AppRoute.VALIDATION_RESULT ||
            route == AppRoute.WORKER_OCCUPANCY ||
            hasPathArgument(route, AppRoute.OCCUPANCY) ->
            role == Role.WORKER

        route == AppRoute.UPCOMING_TICKETS ||
            route == AppRoute.PURCHASE_HISTORY ||
            hasPathArgument(route, AppRoute.MOVIE_DETAIL) ||
            hasPathArgument(route, AppRoute.SEAT_MAP) ||
            hasPathArgument(route, AppRoute.PAYMENT) ||
            hasPathArgument(route, AppRoute.TICKET_DETAIL) ->
            role == Role.CUSTOMER

        else -> false
    }
}

private fun hasPathArgument(route: String, template: String): Boolean {
    val prefix = template.substringBefore("/{")
    if (!route.startsWith("$prefix/")) return false
    val value = route.removePrefix("$prefix/")
    return value.isNotBlank() && '/' !in value
}
