package es.ulpgc.pamn.carteleracine.backend.support

import es.ulpgc.pamn.carteleracine.backend.auth.PasswordHasher
import es.ulpgc.pamn.carteleracine.backend.auth.Role
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import java.util.UUID

/** Cuentas y peticiones de la recuperación de contraseña (spec 005). Cada test usa sus propias cuentas. */
object PasswordResetFixtures {
    const val PASSWORD = "contrasena-de-prueba"
    const val NEW_PASSWORD = "contrasena-nueva-1"

    /**
     * Cuenta creada directamente en la base de datos; devuelve su correo. password null = trabajador sin contraseña.
     * Necesita las tablas: llamar después de startApplication().
     */
    fun createAccount(
        role: Role = Role.CUSTOMER, password: String? = PASSWORD, isActive: Boolean = true, name: String = "Ana",
    ): String {
        val email = "cuenta-${UUID.randomUUID()}@correo.es"
        val hash = password?.let { "'${PasswordHasher.hash(it)}'" } ?: "NULL"
        TestDatabase.execute(TestDatabase.url, "INSERT INTO users (name, email, password_hash, role, is_active) " +
            "VALUES ('$name', '$email', $hash, '$role', $isActive)")
        return email
    }

    fun deactivate(email: String) =
        TestDatabase.execute(TestDatabase.url, "UPDATE users SET is_active = false WHERE email = '$email'")

    suspend fun ApplicationTestBuilder.requestReset(email: String): HttpResponse =
        client.post("/api/v1/auth/password-reset-requests") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"$email"}""")
        }

    suspend fun ApplicationTestBuilder.resetPassword(token: String, newPassword: String = NEW_PASSWORD): HttpResponse =
        client.post("/api/v1/auth/password-resets") {
            contentType(ContentType.Application.Json)
            setBody("""{"token":"$token","newPassword":"$newPassword"}""")
        }

    suspend fun ApplicationTestBuilder.login(email: String, password: String): HttpResponse =
        client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"$email","password":"$password"}""")
        }

    /** Pide el correo de recuperación y devuelve el código de su enlace. */
    suspend fun ApplicationTestBuilder.resetCodeFor(email: String, emails: RecordingEmailSender): String {
        requestReset(email)
        return emails.next().resetCode()
    }
}
