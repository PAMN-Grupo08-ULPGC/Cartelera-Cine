package es.ulpgc.pamn.carteleracine.data.remote

import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import okhttp3.Interceptor
import okhttp3.Response

/** Añade `Authorization: Bearer <token>` a todas las peticiones si hay sesión. */
class AuthInterceptor(private val sessionStore: SessionStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = sessionStore.session.value?.token
            ?: return chain.proceed(chain.request())
        val request = chain.request().newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
        return chain.proceed(request)
    }
}
