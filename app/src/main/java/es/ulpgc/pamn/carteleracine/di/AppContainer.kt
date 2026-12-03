package es.ulpgc.pamn.carteleracine.di

import es.ulpgc.pamn.carteleracine.BuildConfig
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.AuthInterceptor
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Inyección de dependencias a mano (como en el backend, ADR-020): se crea una
 * sola vez en [es.ulpgc.pamn.carteleracine.CarteleraApplication] y los
 * ViewModel reciben de aquí lo que necesitan por constructor.
 */
class AppContainer {
    val sessionStore: SessionStore = InMemorySessionStore()

    // Ignora campos nuevos del backend para no romper la app si el contrato crece
    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(sessionStore))
        .build()

    val apiService: ApiService = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(httpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ApiService::class.java)
}
