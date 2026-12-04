package es.ulpgc.pamn.carteleracine.backend.support

import es.ulpgc.pamn.carteleracine.backend.API_PREFIX
import es.ulpgc.pamn.carteleracine.backend.config.AdminCredentials
import es.ulpgc.pamn.carteleracine.backend.configureApplication
import es.ulpgc.pamn.carteleracine.backend.email.EmailSender
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication

/** Clave de los QR en los tests: ficticia y con más de 32 caracteres (QR_SECRET). */
const val TEST_QR_SECRET = "clave-de-los-tests-para-firmar-los-qr"

/** Dirección base del enlace de recuperación en los tests (PASSWORD_RESET_URL). */
const val TEST_PASSWORD_RESET_URL = "https://cartelera.test/restablecer-contrasena"

/** Arranca la aplicación completa contra la base de datos de los tests (ADR-019). */
fun testApp(
    clock: TestClock = TestClock(),
    databaseUrl: String = TestDatabase.url,
    databasePassword: String = TestDatabase.password,
    databasePoolSize: Int = 2,   // la prueba de concurrencia usa más, para que haya transacciones a la vez
    isSeedDataEnabled: Boolean = true,
    initialAdmin: AdminCredentials? = null,   // ADMIN_EMAIL y ADMIN_PASSWORD; null = sin definir
    emailSender: EmailSender = RecordingEmailSender(),   // nunca Gmail; el test pasa el suyo para leer los correos
    testRoutes: Route.() -> Unit = {},   // rutas que solo existen en los tests
    block: suspend ApplicationTestBuilder.() -> Unit,
) = testApplication {
    environment {
        config = MapApplicationConfig(
            "database.url" to databaseUrl,
            "database.user" to TestDatabase.user,
            "database.password" to databasePassword,
            "database.poolSize" to databasePoolSize.toString(),
            "seedData.enabled" to isSeedDataEnabled.toString(),
            "qr.secret" to TEST_QR_SECRET,
            "passwordReset.url" to TEST_PASSWORD_RESET_URL,
        ).apply {
            initialAdmin?.let { put("admin.email", it.email); put("admin.password", it.password) }
        }
    }
    application {
        configureApplication(clock, emailSender)
        routing { route(API_PREFIX) { testRoutes() } }
    }
    block()
}
