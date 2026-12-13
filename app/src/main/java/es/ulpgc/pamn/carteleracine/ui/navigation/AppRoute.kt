package es.ulpgc.pamn.carteleracine.ui.navigation

/** Rutas de navegación de la app; el contenido de cada destino se conecta aparte. */
object AppRoute {
    const val ROOT_GRAPH = "app-root"
    const val CATALOG = "catalog"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val PASSWORD_RESET = "password-reset"
    const val NEW_PASSWORD = "password-reset/new"

    const val MOVIE_DETAIL = "movie/{movieId}"
    fun movieDetail(movieId: String) = "movie/$movieId"

    const val SEAT_MAP = "seats/{showtimeId}"
    fun seatMap(showtimeId: String) = "seats/$showtimeId"

    const val PAYMENT = "payment/{bookingId}"
    fun payment(bookingId: String) = "payment/$bookingId"

    const val UPCOMING_TICKETS = "tickets/upcoming"
    const val PURCHASE_HISTORY = "tickets/history"
    const val TICKET_DETAIL = "ticket/{ticketId}"
    fun ticketDetail(ticketId: String) = "ticket/$ticketId"

    const val PROFILE = "profile"
    const val WORKER_SCAN = "worker/scan"
    const val WORKER_OCCUPANCY = "worker/occupancy"
    const val VALIDATION_RESULT = "worker/validation-result"
    const val OCCUPANCY = "worker/occupancy/{showtimeId}"
    fun occupancy(showtimeId: String) = "worker/occupancy/$showtimeId"
}
