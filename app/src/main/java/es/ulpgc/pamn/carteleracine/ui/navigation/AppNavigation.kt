package es.ulpgc.pamn.carteleracine.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = AppRoute.CATALOG) {
        composable(AppRoute.CATALOG) {
            PlaceholderDestination(
                title = "Cartelera",
                links = listOf(
                    PlaceholderLink("Iniciar sesión", AppRoute.LOGIN),
                    PlaceholderLink("Registrarse", AppRoute.REGISTER),
                    PlaceholderLink("Detalle de película", AppRoute.movieDetail("demo-movie")),
                    PlaceholderLink("Selección de asientos", AppRoute.seatMap("demo-showtime")),
                    PlaceholderLink("Pago", AppRoute.payment("demo-booking")),
                    PlaceholderLink("Próximas entradas", AppRoute.UPCOMING_TICKETS),
                    PlaceholderLink("Historial", AppRoute.PURCHASE_HISTORY),
                    PlaceholderLink("Detalle de entrada", AppRoute.ticketDetail("demo-ticket")),
                    PlaceholderLink("Perfil", AppRoute.PROFILE),
                    PlaceholderLink("Escaneo", AppRoute.WORKER_SCAN),
                    PlaceholderLink("Resultado de validación", AppRoute.VALIDATION_RESULT),
                    PlaceholderLink("Aforo", AppRoute.occupancy("demo-showtime")),
                ),
                onNavigate = { route -> navController.navigate(route) },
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
                onNavigate = { route -> navController.navigate(route) },
            )
        }
        composable(AppRoute.REGISTER) {
            PlaceholderDestination("Registro", listOf(
                PlaceholderLink("Inicio de sesión", AppRoute.LOGIN),
                PlaceholderLink("Cartelera", AppRoute.CATALOG),
            )) { route -> navController.navigate(route) }
        }
        composable(AppRoute.PASSWORD_RESET) {
            PlaceholderDestination("Recuperación de contraseña", listOf(
                PlaceholderLink("Inicio de sesión", AppRoute.LOGIN),
            )) { route -> navController.navigate(route) }
        }
        composable(
            route = AppRoute.MOVIE_DETAIL,
            arguments = listOf(navArgument("movieId") { type = NavType.StringType }),
        ) {
            PlaceholderDestination("Detalle de película")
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
