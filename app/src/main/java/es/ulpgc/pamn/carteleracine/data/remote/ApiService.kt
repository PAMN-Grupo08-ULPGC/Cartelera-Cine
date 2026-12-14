package es.ulpgc.pamn.carteleracine.data.remote

import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.CinemaShowtime
import es.ulpgc.pamn.carteleracine.data.remote.dto.CreateBookingRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.HealthResponse
import es.ulpgc.pamn.carteleracine.data.remote.dto.LoginRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.data.remote.dto.Occupancy
import es.ulpgc.pamn.carteleracine.data.remote.dto.PasswordReset
import es.ulpgc.pamn.carteleracine.data.remote.dto.PasswordResetRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.RegisterRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatMap
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidation
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidationRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Llamadas al backend. Cada ruta que se añada aquí tiene que estar antes en
 * `docs/spec/openapi.yaml` (constitución, §1). Las rutas son relativas a
 * `BuildConfig.API_BASE_URL`, que ya termina en `/api/v1/`.
 */
interface ApiService {
    @GET("health")
    suspend fun getHealth(): HealthResponse

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthSession

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthSession

    /** Pide el correo de recuperación (RF-15): responde igual exista o no la cuenta. */
    @POST("auth/password-reset-requests")
    suspend fun requestPasswordReset(@Body request: PasswordResetRequest): Response<Unit>

    /** Pone la contraseña nueva con el código del correo. */
    @POST("auth/password-resets")
    suspend fun resetPassword(@Body request: PasswordReset): Response<Unit>

    /** Cines con su ubicación (RF-13). */
    @GET("cinemas")
    suspend fun getCinemas(): List<Cinema>

    /** Cartelera de un cine (RF-04). */
    @GET("cinemas/{cinemaId}/movies")
    suspend fun getMoviesByCinema(@Path("cinemaId") cinemaId: String): List<MovieSummary>

    /** Detalle de una película y sus sesiones en un cine (RF-06). */
    @GET("cinemas/{cinemaId}/movies/{movieId}")
    suspend fun getMovieDetail(
        @Path("cinemaId") cinemaId: String,
        @Path("movieId") movieId: String,
    ): MovieDetail

    /** Sesiones de un cine en un día, para consultar el aforo (RF-14). */
    @GET("cinemas/{cinemaId}/showtimes")
    suspend fun getCinemaShowtimes(
        @Path("cinemaId") cinemaId: String,
        @Query("date") date: String? = null,
    ): List<CinemaShowtime>

    /** Aforo de una sesión (RF-14). */
    @GET("showtimes/{showtimeId}/occupancy")
    suspend fun getShowtimeOccupancy(@Path("showtimeId") showtimeId: String): Occupancy

    /** [authorization] solo para cerrar una sesión que no se ha guardado (cuenta ADMIN, spec app 001). */
    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") authorization: String? = null): Response<Unit>

    @GET("showtimes/{showtimeId}/seats")
    suspend fun getSeatMap(@Path("showtimeId") showtimeId: String): SeatMap

    @POST("bookings")
    suspend fun createBooking(@Body request: CreateBookingRequest): Booking

    /** Pago simulado (RF-08): sin cuerpo; repetirlo devuelve la misma compra. */
    @POST("bookings/{bookingId}/payment")
    suspend fun payBooking(@Path("bookingId") bookingId: String): Purchase

    @DELETE("bookings/{bookingId}")
    suspend fun cancelBooking(@Path("bookingId") bookingId: String): Response<Unit>

    /** Entradas de próximas sesiones del cliente (RF-09). */
    @GET("me/tickets")
    suspend fun getMyTickets(): List<Ticket>

    /** Historial de compras del cliente (RF-09). */
    @GET("me/purchases")
    suspend fun getMyPurchases(): List<Purchase>

    /** Valida una entrada escaneada (RF-10); el servidor decide si el QR es válido. */
    @POST("ticket-validations")
    suspend fun validateTicket(@Body request: TicketValidationRequest): TicketValidation
}
