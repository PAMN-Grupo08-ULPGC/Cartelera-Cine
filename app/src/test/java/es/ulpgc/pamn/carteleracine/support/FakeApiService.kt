package es.ulpgc.pamn.carteleracine.support

import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.HealthResponse
import es.ulpgc.pamn.carteleracine.data.remote.dto.LoginRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.data.remote.dto.RegisterRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.remote.dto.User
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
    override suspend fun login(request: LoginRequest): AuthSession { loginCalls++; return onLogin() }
    override suspend fun register(request: RegisterRequest): AuthSession { registerCalls++; return onRegister() }
    override suspend fun logout(authorization: String?): Response<Unit> {
        logoutAuthorizations += authorization
        return onLogout()
    }
}

fun sessionOf(role: Role) = AuthSession("token-$role", User("id-1", "Ana", "ana@correo.com", role))

/** Error del contrato; [errorsJson] es el array `errors` en JSON, si lo lleva. */
fun problem(status: Int, type: String, errorsJson: String? = null): HttpException {
    val errors = errorsJson?.let { ""","errors":$it""" }.orEmpty()
    val body = """{"type":"$type","title":"x","status":$status$errors}"""
    return HttpException(Response.error<Unit>(status, body.toResponseBody("application/problem+json".toMediaType())))
}
