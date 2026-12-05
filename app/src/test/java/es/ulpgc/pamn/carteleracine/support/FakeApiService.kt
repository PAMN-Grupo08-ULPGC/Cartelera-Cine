package es.ulpgc.pamn.carteleracine.support

import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import es.ulpgc.pamn.carteleracine.data.remote.dto.HealthResponse
import es.ulpgc.pamn.carteleracine.data.remote.dto.LoginRequest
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
    var loginCalls = 0
    var registerCalls = 0
    val logoutAuthorizations = mutableListOf<String?>()

    override suspend fun getHealth() = HealthResponse("UP")
    override suspend fun login(request: LoginRequest): AuthSession { loginCalls++; return onLogin() }
    override suspend fun register(request: RegisterRequest): AuthSession { registerCalls++; return onRegister() }
    override suspend fun logout(authorization: String?): Response<Unit> {
        logoutAuthorizations += authorization
        return onLogout()
    }
}

fun sessionOf(role: Role) = AuthSession("token-$role", User("id-1", "Ana", "ana@correo.com", role))

fun problem(status: Int, type: String) = HttpException(Response.error<Unit>(status,
    """{"type":"$type","title":"x","status":$status}""".toResponseBody("application/problem+json".toMediaType())))
