package es.ulpgc.pamn.carteleracine.backend.database

import es.ulpgc.pamn.carteleracine.backend.support.testApp
import kotlin.test.Test
import kotlin.test.assertFails

class StartupFailureTest {

    @Test
    fun `does not start when the database is unreachable`() {         // escenario 3
        testApp(databaseUrl = "jdbc:postgresql://localhost:1/cartelera") {
            assertFails { startApplication() }
        }
    }
}
