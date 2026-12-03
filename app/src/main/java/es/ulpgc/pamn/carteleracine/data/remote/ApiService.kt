package es.ulpgc.pamn.carteleracine.data.remote

import es.ulpgc.pamn.carteleracine.data.remote.dto.HealthResponse
import retrofit2.http.GET

/**
 * Llamadas al backend. Cada ruta que se añada aquí tiene que estar antes en
 * `docs/spec/openapi.yaml` (constitución, §1). Las rutas son relativas a
 * `BuildConfig.API_BASE_URL`, que ya termina en `/api/v1/`.
 */
interface ApiService {
    @GET("health")
    suspend fun getHealth(): HealthResponse
}
