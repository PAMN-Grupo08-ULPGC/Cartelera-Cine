package es.ulpgc.pamn.carteleracine.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import es.ulpgc.pamn.carteleracine.ui.catalog.CatalogScreen
import es.ulpgc.pamn.carteleracine.ui.detail.MovieDetailScreen
import es.ulpgc.pamn.carteleracine.ui.detail.MovieDetailViewModel
import es.ulpgc.pamn.carteleracine.ui.login.LoginScreen
import es.ulpgc.pamn.carteleracine.ui.register.RegisterScreen
import es.ulpgc.pamn.carteleracine.ui.seats.SeatSelectionScreen
import es.ulpgc.pamn.carteleracine.ui.tickets.MyTicketsScreen
import es.ulpgc.pamn.carteleracine.ui.tickets.TicketDetailScreen
import es.ulpgc.pamn.carteleracine.ui.tickets.TicketsTab

private const val MOVIE_TITLE_KEY = "movieTitle"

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
            Box(Modifier.safeDrawingPadding()) {
                LoginScreen(
                    onLoggedIn = {},  // el cambio de rol ya navega (LaunchedEffect de arriba)
                    onGoToRegister = { navigateTo(AppRoute.REGISTER) },
                    onForgotPassword = { navigateTo(AppRoute.PASSWORD_RESET) },
                    onContinueAsGuest = { navigateTo(AppRoute.CATALOG) },
                )
            }
        }
        composable(AppRoute.REGISTER) {
            RegisterScreen(
                onRegistered = {},
                onGoToLogin = { navController.popBackStack() },
            )
        }
        composable(AppRoute.PASSWORD_RESET) {
            PlaceholderDestination("Recuperación de contraseña", listOf(
                PlaceholderLink("Inicio de sesión", AppRoute.LOGIN),
            )) { route -> navigateTo(route) }
        }
        composable(
            route = AppRoute.MOVIE_DETAIL,
            arguments = listOf(navArgument("movieId") { type = NavType.StringType }),
        ) { entry ->
            val detailViewModel: MovieDetailViewModel = viewModel(factory = MovieDetailViewModel.Factory)
            MovieDetailScreen(
                viewModel = detailViewModel,
                onBack = { navController.popBackStack() },
                onShowtimeSelected = { showtimeId ->
                    // El mapa del contrato no trae el título: lo deja aquí el detalle (spec app/Joel/002)
                    entry.savedStateHandle[MOVIE_TITLE_KEY] = detailViewModel.uiState.value.movie?.title
                    navigateTo(AppRoute.seatMap(showtimeId))
                },
                onLoginRequired = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
                onBackToCatalog = { navigateTo(AppRoute.CATALOG) },
            )
        }
        composable(
            route = AppRoute.SEAT_MAP,
            arguments = listOf(navArgument("showtimeId") { type = NavType.StringType }),
        ) { entry ->
            val movieTitle = remember(entry) {
                navController.previousBackStackEntry?.savedStateHandle?.get<String>(MOVIE_TITLE_KEY).orEmpty()
            }
            Box(Modifier.safeDrawingPadding()) {
                SeatSelectionScreen(
                    showtimeId = checkNotNull(entry.arguments?.getString("showtimeId")),
                    movieTitle = movieTitle,
                    onBooked = { booking -> navigateTo(AppRoute.payment(booking.id)) },
                    onBack = { navController.popBackStack() },
                    onSessionExpired = {},  // al borrarse la sesión se navega al inicio de sesión
                )
            }
        }
        composable(
            route = AppRoute.PAYMENT,
            arguments = listOf(navArgument("bookingId") { type = NavType.StringType }),
        ) {
            PlaceholderDestination("Pago")
        }
        composable(AppRoute.UPCOMING_TICKETS) {
            MyTicketsScreen(
                onBack = { navController.popBackStack() },
                onTicketSelected = { id -> navigateTo(AppRoute.ticketDetail(id)) },
                onLoginRequired = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
                onBackToCatalog = { navigateTo(AppRoute.CATALOG) },
            )
        }
        composable(AppRoute.PURCHASE_HISTORY) {
            MyTicketsScreen(
                initialTab = TicketsTab.HISTORY,
                onBack = { navController.popBackStack() },
                onTicketSelected = { id -> navigateTo(AppRoute.ticketDetail(id)) },
                onLoginRequired = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
                onBackToCatalog = { navigateTo(AppRoute.CATALOG) },
            )
        }
        composable(
            route = AppRoute.TICKET_DETAIL,
            arguments = listOf(navArgument("ticketId") { type = NavType.StringType }),
        ) {
            TicketDetailScreen(
                onBack = { navController.popBackStack() },
                onLoginRequired = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
            )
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
