package es.ulpgc.pamn.carteleracine.data.auth

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import es.ulpgc.pamn.carteleracine.data.remote.dto.LoginRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.PasswordReset
import es.ulpgc.pamn.carteleracine.data.remote.dto.PasswordResetRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.RegisterRequest
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.remote.dto.User
import es.ulpgc.pamn.carteleracine.data.remote.toApiError
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import retrofit2.HttpException
import retrofit2.Response
import kotlin.coroutines.cancellation.CancellationException

/** Resultado de registrarse o iniciar sesión. */
sealed interface AuthResult {
    data class LoggedIn(val user: User) : AuthResult
    data object AdminAccount : AuthResult            // el administrador usa el panel web, no la app
    data class Failed(val error: ApiError) : AuthResult
}

class AuthRepository(private val api: ApiService, private val sessionStore: SessionStore) {

    suspend fun register(name: String, email: String, password: String): AuthResult =
        authenticate { api.register(RegisterRequest(name, email, password)) }

    suspend fun login(email: String, password: String): AuthResult =
        authenticate { api.login(LoginRequest(email, password)) }

    /** Pide el correo de recuperación. Devuelve `null` si la petición ha llegado. */
    suspend fun requestPasswordReset(email: String): ApiError? =
        send { api.requestPasswordReset(PasswordResetRequest(email)) }

    /** Cambia la contraseña. Devuelve `null` si se ha cambiado. */
    suspend fun resetPassword(code: String, newPassword: String): ApiError? {
        val error = send { api.resetPassword(PasswordReset(code, newPassword)) }
        if (error == null) sessionStore.clear()   // el servidor cierra todas las sesiones de la cuenta
        return error
    }

    /** Borra siempre la sesión del dispositivo, conteste o no el servidor (spec, escenarios 9 y 10). */
    suspend fun logout() {
        try {
            api.logout()                   // el interceptor añade el token: por eso se borra después
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (ignored: Exception) {
            // Sin red o servidor caído: el token caducará en el servidor; lo importante es el dispositivo
        } finally {
            sessionStore.clear()
        }
    }

    /** Llamada sin cuerpo de respuesta: Retrofit no lanza excepción con un 4xx, así que se comprueba aquí. */
    private suspend fun send(call: suspend () -> Response<Unit>): ApiError? = try {
        val response = call()
        if (response.isSuccessful) null else HttpException(response).toApiError()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        error.toApiError()
    }

    private suspend fun authenticate(call: suspend () -> AuthSession): AuthResult {
        val session = try {
            call()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return AuthResult.Failed(error.toApiError())
        }
        if (session.user.role == Role.ADMIN) {
            runCatching { api.logout("Bearer ${session.token}") }   // no dejar abierta una sesión que nadie usa
            return AuthResult.AdminAccount
        }
        sessionStore.save(session)
        return AuthResult.LoggedIn(session.user)
    }
}
