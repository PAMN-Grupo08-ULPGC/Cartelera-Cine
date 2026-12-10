package es.ulpgc.pamn.carteleracine.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import es.ulpgc.pamn.carteleracine.ui.catalog.CatalogScreen
import es.ulpgc.pamn.carteleracine.ui.detail.MovieDetailScreen

@Composable
fun AppNavigation(sessionStore: SessionStore) {
    val session by sessionStore.session.collectAsState()
    val role = session?.user?.role
    val startDestination = remember { initialRouteFor(role) }
    val navController = rememberNavController()
    val pendingRoute = remember { mutableStateOf<String?>(null) }
    val previousRole = remember { mutableStateOf(role) }

    LaunchedEffect(role) {
        if (role != previousRole.value) {
            val destination = destinationAfterSessionChange(pendingRoute.value, role)
            pendingRoute.value = null
            navController.navigate(destination) {
                popUpTo(AppRoute.ROOT_GRAPH) { inclusive = false }
                launchSingleTop = true
            }
        }
        previousRole.value = role
    }

    val navigateTo: (String) -> Unit = { route ->
        if (canAccessRoute(route, role)) {
            navController.navigate(route)
        } else if (role == null) {
            pendingRoute.value = route
            navController.navigate(AppRoute.LOGIN)
        } else {
            navController.navigate(initialRouteFor(role))
        }
    }
    NavHost(
        navController = navController,
        startDestination = startDestination,
        route = AppRoute.ROOT_GRAPH,
    ) {
        composable(AppRoute.CATALOG) {
            CatalogScreen(
                onMovieSelected = { movieId -> navigateTo(AppRoute.movieDetail(movieId)) },
            )
        }
        composable(AppRoute.LOGIN) {
            PlaceholderDestination(
                title = "Inicio de sesión",
                links = listOf(
                    PlaceholderLink("Cartelera", AppRoute.CATALOG),
                    PlaceholderLink("Registrarse", AppRoute.REGISTER),
                    PlaceholderLink("Recuperar contraseña", AppRoute.PASSWORD_RESET),
                ),
                onNavigate = navigateTo,
            )
        }
        composable(AppRoute.REGISTER) {
            PlaceholderDestination("Registro", listOf(
                PlaceholderLink("Inicio de sesión", AppRoute.LOGIN),
                PlaceholderLink("Cartelera", AppRoute.CATALOG),
            )) { route -> navigateTo(route) }
        }
        composable(AppRoute.PASSWORD_RESET) {
            PlaceholderDestination("Recuperación de contraseña", listOf(
                PlaceholderLink("Inicio de sesión", AppRoute.LOGIN),
            )) { route -> navigateTo(route) }
        }
        composable(
            route = AppRoute.MOVIE_DETAIL,
            arguments = listOf(navArgument("movieId") { type = NavType.StringType }),
        ) {
            MovieDetailScreen(
                onBack = { navController.popBackStack() },
                onShowtimeSelected = { showtimeId -> navigateTo(AppRoute.seatMap(showtimeId)) },
                onLoginRequired = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
                onBackToCatalog = { navigateTo(AppRoute.CATALOG) },
            )
        }
        composable(
            route = AppRoute.SEAT_MAP,
            arguments = listOf(navArgument("showtimeId") { type = NavType.StringType }),
        ) {
            PlaceholderDestination("Selección de asientos")
        }
        composable(
            route = AppRoute.PAYMENT,
            arguments = listOf(navArgument("bookingId") { type = NavType.StringType }),
        ) {
            PlaceholderDestination("Pago")
        }
        composable(AppRoute.UPCOMING_TICKETS) {
            PlaceholderDestination("Próximas entradas")
        }
        composable(AppRoute.PURCHASE_HISTORY) {
            PlaceholderDestination("Historial")
        }
        composable(
            route = AppRoute.TICKET_DETAIL,
            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
        ) {
            PlaceholderDestination("Detalle de entrada")
        }
        composable(AppRoute.PROFILE) {
            PlaceholderDestination("Perfil")
        }
        composable(AppRoute.WORKER_SCAN) {
            PlaceholderDestination("Escaneo de entradas")
        }
        composable(AppRoute.VALIDATION_RESULT) {
            PlaceholderDestination("Resultado de validación")
        }
        composable(
            route = AppRoute.OCCUPANCY,
            arguments = listOf(navArgument("showtimeId") { type = NavType.StringType }),
        ) {
            PlaceholderDestination("Aforo")
        }
    }
}
