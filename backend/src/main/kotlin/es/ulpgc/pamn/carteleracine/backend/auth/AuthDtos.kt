package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.errors.Validatable
import es.ulpgc.pamn.carteleracine.backend.errors.fieldRules
import kotlinx.serialization.Serializable

const val MAX_PASSWORD_LENGTH = 128

/** El mismo correo con mayúsculas o espacios alrededor es la misma cuenta (spec 002, decisión 2). */
fun normalizeEmail(email: String): String = email.trim().lowercase()

/** Cuerpo de POST /auth/register. Sin campo role: un `role` en el JSON da 400 (escenario 4). */
@Serializable
data class RegisterRequest(val name: String, val email: String, val password: String) : Validatable {
    val trimmedName: String get() = name.trim()
    val normalizedEmail: String get() = normalizeEmail(email)

    override fun validate() = fieldRules {
        notBlank("name", trimmedName)
        noControlCharacters("name", trimmedName)
        maxLength("name", trimmedName, UsersTable.NAME_MAX_LENGTH)
        email("email", normalizedEmail)
        maxLength("email", normalizedEmail, UsersTable.EMAIL_MAX_LENGTH)
        minLength("password", password, MIN_PASSWORD_LENGTH)   // la contraseña no se recorta
        maxLength("password", password, MAX_PASSWORD_LENGTH)
    }

    override fun toString() = "RegisterRequest(***)"   // sin datos personales ni contraseña (RNF-05)
}

/** Cuerpo de POST /auth/login. Sin validación de formato: un correo mal escrito simplemente no existe (401). */
@Serializable
data class LoginRequest(val email: String, val password: String) {
    override fun toString() = "LoginRequest(***)"
}

/** Cuerpo de POST /auth/password-reset-requests (RF-15): las mismas reglas del correo que en el registro. */
@Serializable
data class PasswordResetRequest(val email: String) : Validatable {
    val normalizedEmail: String get() = normalizeEmail(email)

    override fun validate() = fieldRules {
        email("email", normalizedEmail)
        maxLength("email", normalizedEmail, UsersTable.EMAIL_MAX_LENGTH)
    }

    override fun toString() = "PasswordResetRequest(***)"
}

/** Cuerpo de POST /auth/password-resets: el código del correo y la contraseña nueva, con las reglas del registro. */
@Serializable
data class PasswordReset(val token: String, val newPassword: String) : Validatable {
    override fun validate() = fieldRules {
        notBlank("token", token)
        minLength("newPassword", newPassword, MIN_PASSWORD_LENGTH)
        maxLength("newPassword", newPassword, MAX_PASSWORD_LENGTH)
    }

    override fun toString() = "PasswordReset(***)"
}

/** Datos públicos de una cuenta: nunca lleva la contraseña ni su hash. */
@Serializable
data class UserResponse(val id: String, val name: String, val email: String, val role: Role)

/** Respuesta del registro y del inicio de sesión. */
@Serializable
data class AuthSession(val token: String, val user: UserResponse)
