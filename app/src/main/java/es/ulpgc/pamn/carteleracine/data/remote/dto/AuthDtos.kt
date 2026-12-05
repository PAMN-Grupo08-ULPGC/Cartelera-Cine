package es.ulpgc.pamn.carteleracine.data.remote.dto

import kotlinx.serialization.Serializable

// Esquemas de autenticación de `docs/spec/openapi.yaml`. Los nombres de los
// campos coinciden con los del JSON, así que no hace falta @SerialName.

@Serializable
enum class Role { CUSTOMER, WORKER, ADMIN }

@Serializable
data class User(
    val id: String,
    val name: String,
    val email: String,
    val role: Role,
)

/** Respuesta del registro y del inicio de sesión. */
@Serializable
data class AuthSession(
    val token: String,
    val user: User,
)

@Serializable
data class RegisterRequest(val name: String, val email: String, val password: String) {
    override fun toString() = "RegisterRequest(name=$name, email=$email, password=***)"  // nunca la contraseña en un log
}

@Serializable
data class LoginRequest(val email: String, val password: String) {
    override fun toString() = "LoginRequest(email=$email, password=***)"
}
