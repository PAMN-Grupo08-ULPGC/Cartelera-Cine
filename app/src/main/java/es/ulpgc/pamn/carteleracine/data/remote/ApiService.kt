package es.ulpgc.pamn.carteleracine.data.remote

import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import es.ulpgc.pamn.carteleracine.data.remote.dto.HealthResponse
import es.ulpgc.pamn.carteleracine.data.remote.dto.LoginRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.RegisterRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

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

    /** [authorization] solo para cerrar una sesión que no se ha guardado (cuenta ADMIN, spec app 001). */
    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") authorization: String? = null): Response<Unit>
}
