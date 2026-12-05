package es.ulpgc.pamn.carteleracine.backend.config

import io.ktor.server.config.ApplicationConfig
import es.ulpgc.pamn.carteleracine.backend.support.TEST_QR_SECRET
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.config.mergeWith
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class AppConfigTest {

    private val validValues = listOf(
        "database.url" to "jdbc:postgresql://localhost:5432/cartelera",
        "database.user" to "cartelera",
        "database.password" to "secreta",
        "database.poolSize" to "10",
        "seedData.enabled" to "false",
        "qr.secret" to TEST_QR_SECRET,
    )

    private fun configWith(vararg overrides: Pair<String, String>) =
        MapApplicationConfig(*validValues.toTypedArray()).apply { overrides.forEach { (key, value) -> put(key, value) } }

    @Test
    fun `application yaml defaults are valid`() {
        // El YAML no trae clave del QR: es obligatoria y solo se lee del entorno
        val config = ApplicationConfig("application.yaml")
            .mergeWith(MapApplicationConfig("qr.secret" to TEST_QR_SECRET)).toAppConfig()
        assertEquals(10, config.database.poolSize)
        assertFalse(config.isSeedDataEnabled)
    }

    @Test
    fun `rejects a pool size that is not a positive integer`() {
        for (value in listOf("0", "-1", "abc")) {
            val error = assertFailsWith<InvalidConfigException> {
                configWith("database.poolSize" to value).toAppConfig()
            }
            assertContains(error.message!!, "DB_POOL_SIZE")
        }
    }

    @Test
    fun `rejects a seed flag that is not a boolean`() {
        val error = assertFailsWith<InvalidConfigException> {
            configWith("seedData.enabled" to "si").toAppConfig()
        }
        assertContains(error.message!!, "SEED_DATA_ENABLED")
    }

    @Test
    fun `reads the initial admin only when email and password are present`() {
        assertNull(configWith("admin.email" to "admin@cartelera.test").toAppConfig().initialAdmin)
        val admin = configWith("admin.email" to "admin@cartelera.test", "admin.password" to "clave-larga")
            .toAppConfig().initialAdmin
        assertEquals("admin@cartelera.test", admin?.email)
    }

    @Test
    fun `rejects a missing QR secret`() {
        val config = MapApplicationConfig(*validValues.filter { it.first != "qr.secret" }.toTypedArray())
        val error = assertFailsWith<InvalidConfigException> { config.toAppConfig() }
        assertContains(error.message!!, "QR_SECRET")
    }

    @Test
    fun `rejects a QR secret shorter than 32 characters without showing it`() {
        val shortSecret = "a".repeat(QR_SECRET_MIN_LENGTH - 1)
        val error = assertFailsWith<InvalidConfigException> { configWith("qr.secret" to shortSecret).toAppConfig() }
        assertContains(error.message!!, "QR_SECRET")
        assertFalse(shortSecret in error.message!!)
    }

    @Test
    fun `accepts a QR secret of exactly 32 characters`() {
        val secret = "b".repeat(QR_SECRET_MIN_LENGTH)
        assertEquals(secret, configWith("qr.secret" to secret).toAppConfig().qrSecret)
    }

    @Test
    fun `secrets never appear in toString`() {
        val config = configWith("admin.email" to "a@cartelera.test", "admin.password" to "clave-larga").toAppConfig()
        assertFalse("secreta" in config.toString())
        assertFalse("clave-larga" in config.toString())
        assertFalse(TEST_QR_SECRET in config.toString())
    }
}
