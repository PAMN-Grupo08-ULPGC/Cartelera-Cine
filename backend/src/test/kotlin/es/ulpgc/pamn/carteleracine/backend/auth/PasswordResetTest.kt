package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.NEW_PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.PASSWORD
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.createAccount
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.deactivate
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.login
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetCodeFor
import es.ulpgc.pamn.carteleracine.backend.support.PasswordResetFixtures.resetPassword
import es.ulpgc.pamn.carteleracine.backend.support.RecordingEmailSender
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Escenarios 3–8 y 10 de la spec 005: poner la contraseña nueva con el código del correo (RF-15). */
class PasswordResetTest {

    private val emails = RecordingEmailSender()

    private suspend fun assertLinkInvalid(response: HttpResponse) {
        assertEquals(HttpStatusCode.Gone, response.status)
        assertEquals(RESET_LINK_INVALID, Json.parseToJsonElement(response.bodyAsText()).jsonObject
            .getValue("type").jsonPrimitive.content)
    }

    private fun passwordHashOf(email: String) =
        TestDatabase.queryOne(TestDatabase.url, "SELECT password_hash FROM users WHERE email = '$email'")

    @Test
    fun `a valid code changes the password and closes every session`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val email = createAccount()
        val sessions = List(2) {
            Json.parseToJsonElement(login(email, PASSWORD).bodyAsText()).jsonObject.getValue("token").jsonPrimitive.content
        }

        val response = resetPassword(resetCodeFor(email, emails))

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals("", response.bodyAsText())
        assertEquals(HttpStatusCode.OK, login(email, NEW_PASSWORD).status)
        assertEquals(HttpStatusCode.Unauthorized, login(email, PASSWORD).status)
        for (token in sessions) {
            assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/me") { bearerAuth(token) }.status)
        }
    }

    @Test
    fun `a used code is rejected and the first change stays`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val email = createAccount()
        val code = resetCodeFor(email, emails)

        assertEquals(HttpStatusCode.NoContent, resetPassword(code, NEW_PASSWORD).status)
        assertLinkInvalid(resetPassword(code, "otra-contrasena-2"))

        assertEquals(HttpStatusCode.OK, login(email, NEW_PASSWORD).status)
        assertEquals(HttpStatusCode.Unauthorized, login(email, "otra-contrasena-2").status)
    }

    @Test
    fun `a code expires exactly 30 minutes after the request`() {
        val clock = TestClock()
        testApp(clock, emailSender = emails) {
            startApplication()   // crea las tablas antes de insertar cuentas directamente
            val lastMoment = createAccount()
            val lastMomentCode = resetCodeFor(lastMoment, emails)
            clock.advance(Duration.ofMinutes(30).minusMillis(1))
            assertEquals(HttpStatusCode.NoContent, resetPassword(lastMomentCode).status)

            val expired = createAccount()
            val expiredCode = resetCodeFor(expired, emails)
            val hashBefore = passwordHashOf(expired)
            clock.advance(Duration.ofMinutes(30))   // justo en expiresAt: ya cuenta como caducado
            assertLinkInvalid(resetPassword(expiredCode))
            assertEquals(hashBefore, passwordHashOf(expired))
        }
    }

    @Test
    fun `an invented code is rejected`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        assertLinkInvalid(resetPassword(SessionTokens.generate()))
    }

    @Test
    fun `invalid data is rejected without spending the code`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val email = createAccount()
        val code = resetCodeFor(email, emails)

        val shortPassword = resetPassword(code, "1234567")
        val blankCode = resetPassword("  ")

        for ((response, field) in listOf(shortPassword to "newPassword", blankCode to "token")) {
            assertEquals(HttpStatusCode.BadRequest, response.status)
            assertContains(response.bodyAsText(), ProblemTypes.VALIDATION_FAILED)
            assertContains(response.bodyAsText(), "\"$field\"")
        }
        assertEquals(HttpStatusCode.NoContent, resetPassword(code).status)
    }

    @Test
    fun `a code issued before the account was deactivated is rejected`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val email = createAccount(Role.WORKER)
        val code = resetCodeFor(email, emails)
        val hashBefore = passwordHashOf(email)
        deactivate(email)

        assertLinkInvalid(resetPassword(code))

        assertEquals(hashBefore, passwordHashOf(email))
        assertEquals("1", TestDatabase.queryOne(TestDatabase.url,   // la excepción deshizo también el «usado»
            "SELECT count(*) FROM password_reset_tokens WHERE token_hash = '${SessionTokens.fingerprintOf(code)}' " +
                "AND used_at IS NULL"))
    }

    @Test
    fun `only the code of the last email works`() = testApp(emailSender = emails) {
        startApplication()   // crea las tablas antes de insertar cuentas directamente
        val email = createAccount()
        val firstCode = resetCodeFor(email, emails)
        val secondCode = resetCodeFor(email, emails)

        assertLinkInvalid(resetPassword(firstCode))
        assertEquals(HttpStatusCode.NoContent, resetPassword(secondCode).status)
    }
}
