package es.ulpgc.pamn.carteleracine.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.booking.Checkout
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import es.ulpgc.pamn.carteleracine.ui.catalog.CatalogScreen
import es.ulpgc.pamn.carteleracine.ui.detail.MovieDetailScreen
import es.ulpgc.pamn.carteleracine.ui.detail.MovieDetailViewModel
import es.ulpgc.pamn.carteleracine.ui.login.LoginScreen
import es.ulpgc.pamn.carteleracine.ui.passwordreset.NewPasswordScreen
import es.ulpgc.pamn.carteleracine.ui.passwordreset.RequestResetScreen
import es.ulpgc.pamn.carteleracine.ui.payment.PaymentScreen
import es.ulpgc.pamn.carteleracine.ui.profile.ProfileScreen
import es.ulpgc.pamn.carteleracine.ui.register.RegisterScreen
import es.ulpgc.pamn.carteleracine.ui.seats.SeatSelectionScreen
import es.ulpgc.pamn.carteleracine.ui.tickets.MyTicketsScreen
import es.ulpgc.pamn.carteleracine.ui.tickets.TicketDetailScreen
import es.ulpgc.pamn.carteleracine.ui.tickets.TicketsTab
import es.ulpgc.pamn.carteleracine.ui.worker.occupancy.OccupancyContext
import es.ulpgc.pamn.carteleracine.ui.worker.occupancy.OccupancyScreen
import es.ulpgc.pamn.carteleracine.ui.worker.occupancy.OccupancySessionsScreen
import es.ulpgc.pamn.carteleracine.ui.worker.occupancy.readOccupancyContext
import es.ulpgc.pamn.carteleracine.ui.worker.occupancy.saveOccupancyContext
import es.ulpgc.pamn.carteleracine.ui.worker.scan.ValidationResultScreen
import es.ulpgc.pamn.carteleracine.ui.worker.scan.WorkerScanScreen
import es.ulpgc.pamn.carteleracine.ui.worker.scan.WorkerScanViewModel

private const val MOVIE_TITLE_KEY = "movieTitle"

@Composable
fun AppNavigation(
    sessionStore: SessionStore,
    resetCode: String? = null,                  // código de un enlace de recuperación recién abierto
    onResetCodeConsumed: () -> Unit = {},
    openTicketId: String? = null,               // entrada que pide abrir una notificación
    onOpenTicketConsumed: () -> Unit = {},
) {
    val session by sessionStore.session.collectAsState()
    val role = session?.user?.role
    val startDestination = remember { initialRouteFor(role) }
    val navController = rememberNavController()
    val pendingRoute = remember { mutableStateOf<String?>(null) }
    val previousRole = remember { mutableStateOf(role) }
    val application = LocalContext.current.applicationContext as CarteleraApplication
    val checkoutStore = application.container.checkoutStore
    var hasChangedPassword by rememberSaveable { mutableStateOf(false) }   // aviso en el inicio de sesión

    LaunchedEffect(role) {
        if (role != null) hasChangedPassword = false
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
    // Tras pagar se vacía la pila: atrás no puede volver al formulario ni a los asientos
    val leavePayment: () -> Unit = {
        navController.navigate(AppRoute.CATALOG) {
            popUpTo(AppRoute.ROOT_GRAPH) { inclusive = false }
        }
    }
    // Pestañas principales: cambiar de pestaña no apila pantallas y recupera su estado
    val openTab: (MainTab) -> Unit = { tab ->
        if (tab == MainTab.CATALOG) {
            // La cartelera es la base de la pila: se vuelve a ella. Restaurar su estado guardado
            // devolvería la pila que tenía encima (la pestaña de entradas) y no se movería.
            if (!navController.popBackStack(AppRoute.CATALOG, inclusive = false)) {
                navController.navigate(AppRoute.CATALOG) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        } else if (canAccessRoute(tab.route, role)) {
            navController.navigate(tab.route) {
                popUpTo(AppRoute.CATALOG) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navigateTo(tab.route)  // sin sesión lleva al inicio de sesión
        }
    }
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val selectedTab = mainTabFor(currentRoute)?.takeIf { role != Role.WORKER }
    // Sin insets propios: cada pantalla aplica los suyos y la barra inferior, los de la navegación del sistema
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = { if (selectedTab != null) MainBottomBar(selectedTab, openTab) },
    ) { innerPadding ->
    NavHost(
        navController = navController,
        startDestination = startDestination,
        route = AppRoute.ROOT_GRAPH,
        modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding),
    ) {
        composable(AppRoute.CATALOG) {
            CatalogScreen(
                onMovieSelected = { movieId -> navigateTo(AppRoute.movieDetail(movieId)) },
                isLoggedIn = role != null,
                onAccount = { navigateTo(if (role == null) AppRoute.LOGIN else AppRoute.PROFILE) },
            )
        }
        composable(AppRoute.LOGIN) {
            Box(Modifier.safeDrawingPadding()) {
                LoginScreen(
                    onLoggedIn = {},  // el cambio de rol ya navega (LaunchedEffect de arriba)
                    onGoToRegister = { navigateTo(AppRoute.REGISTER) },
                    onForgotPassword = {
                        hasChangedPassword = false
                        navigateTo(AppRoute.PASSWORD_RESET)
                    },
                    onContinueAsGuest = { navigateTo(AppRoute.CATALOG) },
                    hasChangedPassword = hasChangedPassword,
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
            RequestResetScreen(
                onBack = { navController.popBackStack() },
                onEnterCode = { navigateTo(AppRoute.NEW_PASSWORD) },
            )
        }
        composable(AppRoute.NEW_PASSWORD) {
            NewPasswordScreen(
                linkCode = resetCode,
                onLinkCodeConsumed = onResetCodeConsumed,
                onPasswordChanged = {
                    hasChangedPassword = true
                    navController.navigate(AppRoute.LOGIN) {
                        popUpTo(AppRoute.ROOT_GRAPH) { inclusive = false }
                        launchSingleTop = true
                    }
                },
                onRequestAnother = {
                    // Si se llegó por el enlace, la pantalla del correo no está debajo: se abre en su lugar
                    if (!navController.popBackStack(AppRoute.PASSWORD_RESET, inclusive = false)) {
                        navController.navigate(AppRoute.PASSWORD_RESET) {
                            popUpTo(AppRoute.NEW_PASSWORD) { inclusive = true }
                        }
                    }
                },
                onBack = { navController.popBackStack() },
            )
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
                    onBooked = { booking, seatMap ->
                        // La pantalla de pago no puede consultar la reserva: se le deja aquí (spec app/Joel/003)
                        checkoutStore.checkout = Checkout(booking, movieTitle, seatMap.hallName, seatMap.startsAt)
                        navigateTo(AppRoute.payment(booking.id))
                    },
                    onBack = { navController.popBackStack() },
                    onSessionExpired = {},  // al borrarse la sesión se navega al inicio de sesión
                )
            }
        }
        composable(
            route = AppRoute.PAYMENT,
            arguments = listOf(navArgument("bookingId") { type = NavType.StringType }),
        ) { entry ->
            Box(Modifier.safeDrawingPadding()) {
                PaymentScreen(
                    bookingId = checkNotNull(entry.arguments?.getString("bookingId")),
                    onBack = { navController.popBackStack() },
                    onViewTickets = {
                        leavePayment()
                        navigateTo(AppRoute.UPCOMING_TICKETS)
                    },
                    onGoToCatalog = leavePayment,
                )
            }
        }
        composable(AppRoute.UPCOMING_TICKETS) {
            MyTicketsScreen(
                onBack = null,  // es una pestaña principal
                onTicketSelected = { id -> navigateTo(AppRoute.ticketDetail(id)) },
                onLoginRequired = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
                onBackToCatalog = { navigateTo(AppRoute.CATALOG) },
            )
        }
        composable(AppRoute.PURCHASE_HISTORY) {
            MyTicketsScreen(
                initialTab = TicketsTab.HISTORY,
                onBack = null,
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
            ProfileScreen(
                onUpcomingTickets = { openTab(MainTab.TICKETS) },
                onPurchaseHistory = { navigateTo(AppRoute.PURCHASE_HISTORY) },
                onScan = { navController.popBackStack(AppRoute.WORKER_SCAN, inclusive = false) },
                onOccupancy = { navigateTo(AppRoute.WORKER_OCCUPANCY) },
                // El cliente llega por la barra inferior; el trabajador, desde el escáner
                onBack = if (role == Role.WORKER) ({ navController.popBackStack() }) else null,
            )
        }
        composable(AppRoute.WORKER_SCAN) {
            WorkerScanScreen(
                viewModel = viewModel(factory = WorkerScanViewModel.Factory),
                onLoginRequired = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
                onResult = { navController.navigate(AppRoute.VALIDATION_RESULT) },
                onAforo = { navigateTo(AppRoute.WORKER_OCCUPANCY) },
                onAccount = { navigateTo(AppRoute.PROFILE) },
            )
        }
        composable(AppRoute.WORKER_OCCUPANCY) { entry ->
            OccupancySessionsScreen(
                onBack = { navController.popBackStack() },
                onSessionSelected = { context, showtimeId ->
                    entry.savedStateHandle.saveOccupancyContext(context)
                    navigateTo(AppRoute.occupancy(showtimeId))
                },
                onLogin = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
            )
        }
        composable(AppRoute.VALIDATION_RESULT) { entry ->
            val scanEntry = remember { navController.getBackStackEntry(AppRoute.WORKER_SCAN) }
            ValidationResultScreen(
                viewModel = viewModel(
                    viewModelStoreOwner = scanEntry,
                    factory = WorkerScanViewModel.Factory,
                ),
                onScanAnother = { navController.popBackStack() },
                onAforo = { ticket ->
                    entry.savedStateHandle.saveOccupancyContext(
                        OccupancyContext(
                            movieTitle = ticket.movieTitle,
                            cinemaName = ticket.cinemaName,
                            hallName = ticket.hallName,
                            startsAt = ticket.startsAt,
                        ),
                    )
                    navigateTo(AppRoute.occupancy(ticket.showtimeId))
                },
            )
        }
        composable(
            route = AppRoute.OCCUPANCY,
            arguments = listOf(navArgument("showtimeId") { type = NavType.StringType }),
        ) { entry ->
            val context = remember(entry) {
                navController.previousBackStackEntry?.savedStateHandle?.readOccupancyContext()
            }
            OccupancyScreen(
                context = context,
                onBack = { navController.popBackStack() },
                onLogin = { navigateTo(AppRoute.LOGIN) },
                onRoleHome = { navigateTo(initialRouteFor(role)) },
            )
        }
    }
    }
    // Después del NavHost, para que el grafo ya exista cuando la app arranca desde el enlace
    LaunchedEffect(resetCode) {
        if (resetCode != null) navController.navigate(AppRoute.NEW_PASSWORD) { launchSingleTop = true }
    }
    LaunchedEffect(openTicketId) {
        if (openTicketId != null) {
            ticketRouteFromNotification(openTicketId, role)?.let { navController.navigate(it) }
            onOpenTicketConsumed()
        }
    }
}
