package es.ulpgc.pamn.carteleracine.support

import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.CinemaShowtime
import es.ulpgc.pamn.carteleracine.data.remote.dto.HealthResponse
import es.ulpgc.pamn.carteleracine.data.remote.dto.LoginRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.data.remote.dto.Occupancy
import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.RegisterRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidation
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidationRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.User
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatMap
import es.ulpgc.pamn.carteleracine.data.remote.dto.CreateBookingRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking
import es.ulpgc.pamn.carteleracine.data.remote.dto.PasswordReset
import es.ulpgc.pamn.carteleracine.data.remote.dto.PasswordResetRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

/** Servidor falso: cada test dice qué responde y comprueba qué se ha llamado. */
class FakeApiService : ApiService {
    var onLogin: () -> AuthSession = { error("login sin configurar") }
    var onRegister: () -> AuthSession = { error("register sin configurar") }
    var onLogout: () -> Response<Unit> = { Response.success(Unit) }
    var onCinemas: () -> List<Cinema> = { error("cinemas sin configurar") }
    var onMoviesByCinema: (String) -> List<MovieSummary> = { error("cartelera sin configurar") }
    var onMovieDetail: (String, String) -> MovieDetail = { _, _ -> error("detalle sin configurar") }
    var loginCalls = 0
    var registerCalls = 0
    val logoutAuthorizations = mutableListOf<String?>()
    val requestedCinemaIds = mutableListOf<String>()
    val requestedMovieDetailIds = mutableListOf<Pair<String, String>>()

    var onSeatMap: () -> SeatMap = { error("getSeatMap sin configurar") }
    var onCreateBooking: () -> Booking = { error("createBooking sin configurar") }
    var seatMapCalls = 0
    val bookingRequests = mutableListOf<CreateBookingRequest>()

    var onMyTickets: () -> List<Ticket> = { error("tickets sin configurar") }
    var onMyPurchases: () -> List<Purchase> = { error("compras sin configurar") }
    var ticketsCalls = 0
    var purchasesCalls = 0

    var onValidateTicket: () -> TicketValidation = { error("validateTicket sin configurar") }
    val validatedQrCodes = mutableListOf<String>()

    override suspend fun getMyTickets(): List<Ticket> { ticketsCalls++; return onMyTickets() }
    override suspend fun getMyPurchases(): List<Purchase> { purchasesCalls++; return onMyPurchases() }
    override suspend fun validateTicket(request: TicketValidationRequest): TicketValidation {
        validatedQrCodes += request.qrCode
        return onValidateTicket()
    }

    override suspend fun getSeatMap(showtimeId: String): SeatMap { seatMapCalls++; return onSeatMap() }
    override suspend fun createBooking(request: CreateBookingRequest): Booking {
        bookingRequests += request
        return onCreateBooking()
    }
    var onPay: () -> Purchase = { error("payBooking sin configurar") }
    var onCancel: () -> Response<Unit> = { Response.success(Unit) }
    val paidBookingIds = mutableListOf<String>()
    val cancelledBookingIds = mutableListOf<String>()

    override suspend fun payBooking(bookingId: String): Purchase { paidBookingIds += bookingId; return onPay() }
    override suspend fun cancelBooking(bookingId: String): Response<Unit> {
        cancelledBookingIds += bookingId
        return onCancel()
    }
    var onRequestReset: () -> Response<Unit> = { Response.success(Unit) }
    var onResetPassword: () -> Response<Unit> = { Response.success(Unit) }
    val resetRequests = mutableListOf<PasswordResetRequest>()
    val passwordResets = mutableListOf<PasswordReset>()

    override suspend fun requestPasswordReset(request: PasswordResetRequest): Response<Unit> {
        resetRequests += request
        return onRequestReset()
    }
    override suspend fun resetPassword(request: PasswordReset): Response<Unit> {
        passwordResets += request
        return onResetPassword()
    }

    override suspend fun getHealth() = HealthResponse("UP")
    override suspend fun getCinemas(): List<Cinema> = onCinemas()
    override suspend fun getMoviesByCinema(cinemaId: String): List<MovieSummary> {
        requestedCinemaIds += cinemaId
        return onMoviesByCinema(cinemaId)
    }
    override suspend fun getMovieDetail(cinemaId: String, movieId: String): MovieDetail {
        requestedMovieDetailIds += cinemaId to movieId
        return onMovieDetail(cinemaId, movieId)
    }
    var onCinemaShowtimes: (String, String?) -> List<CinemaShowtime> =
        { _, _ -> error("showtimes sin configurar") }
    var onOccupancy: (String) -> Occupancy = { error("aforo sin configurar") }
    val requestedShowtimeQueries = mutableListOf<Pair<String, String?>>()
    val requestedOccupancyIds = mutableListOf<String>()

    override suspend fun getCinemaShowtimes(cinemaId: String, date: String?): List<CinemaShowtime> {
        requestedShowtimeQueries += cinemaId to date
        return onCinemaShowtimes(cinemaId, date)
    }

    override suspend fun getShowtimeOccupancy(showtimeId: String): Occupancy {
        requestedOccupancyIds += showtimeId
        return onOccupancy(showtimeId)
    }
    override suspend fun login(request: LoginRequest): AuthSession { loginCalls++; return onLogin() }
    override suspend fun register(request: RegisterRequest): AuthSession { registerCalls++; return onRegister() }
    override suspend fun logout(authorization: String?): Response<Unit> {
        logoutAuthorizations += authorization
        return onLogout()
    }
}

fun sessionOf(role: Role) = AuthSession("token-$role", User("id-1", "Ana", "ana@correo.com", role))

/** Error del contrato; [errorsJson] es el array `errors` en JSON, si lo lleva. */
fun problem(status: Int, type: String, errorsJson: String? = null, extraJson: String? = null): HttpException {
    val errors = errorsJson?.let { ""","errors":$it""" }.orEmpty()
    val extra = extraJson?.let { ",$it" }.orEmpty()
    val body = """{"type":"$type","title":"x","status":$status$errors$extra}"""
    return HttpException(Response.error<Unit>(status, body.toResponseBody("application/problem+json".toMediaType())))
}
