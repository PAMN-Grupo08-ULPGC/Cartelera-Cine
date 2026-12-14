package es.ulpgc.pamn.carteleracine.backend.database

import es.ulpgc.pamn.carteleracine.backend.support.captureLogs
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import kotlin.test.Test
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StartupFailureTest {

    @Test
    fun `does not start when the database is unreachable and the log says why`() {   // escenario 3
        val password = "clave-que-no-debe-salir"
        val logs = captureLogs("DatabaseFactory") {
            testApp(databaseUrl = "jdbc:postgresql://localhost:1/cartelera", databasePassword = password) {
                assertFails { startApplication() }
            }
        }
        assertTrue(logs.any { "No se pudo conectar a PostgreSQL" in it.formattedMessage }, "$logs")
        assertFalse(logs.any { password in it.formattedMessage })
    }
}
