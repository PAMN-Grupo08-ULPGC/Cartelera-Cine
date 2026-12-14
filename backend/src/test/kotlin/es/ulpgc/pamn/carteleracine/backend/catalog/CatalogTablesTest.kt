package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CatalogTablesTest {

    private companion object {
        val SEED_HALL_ID: UUID = UUID.fromString("a0000000-0000-0000-0000-000000000011")   // Sala 1: 8 filas de 12 asientos
        const val SEATS_IN_SEED_HALL = 96
        const val SEED_HALL_CINEMA = "OCINE Premium 7 Palmas"

        val database: Database by lazy {
            val url = TestDatabase.createEmptyDatabase("catalog_${System.nanoTime()}")
                .also { testApp(databaseUrl = it) { startApplication() } }   // migraciones + seed
            Database.connect(url, user = TestDatabase.user, password = TestDatabase.password)
        }
    }

    private fun gridPosition(row: String, number: Int) = transaction(database) {
        SeatsTable.selectAll()
            .where { (SeatsTable.hallId eq SEED_HALL_ID) and (SeatsTable.rowLabel eq row) and (SeatsTable.number eq number) }
            .single()
            .let { it[SeatsTable.gridRow] to it[SeatsTable.gridColumn] }
    }

    @Test
    fun `reads a seed hall with its grid size and seats`() {
        val hall = transaction(database) { HallsTable.selectAll().where { HallsTable.id eq SEED_HALL_ID }.single() }
        assertEquals("Sala 1", hall[HallsTable.name])
        assertEquals(8 to 13, hall[HallsTable.gridRows] to hall[HallsTable.gridColumns])

        val seatCount = transaction(database) { SeatsTable.selectAll().where { SeatsTable.hallId eq SEED_HALL_ID }.count() }
        assertEquals(SEATS_IN_SEED_HALL.toLong(), seatCount)
    }

    @Test
    fun `seats keep their grid position and skip the aisle`() {
        assertEquals(1 to 1, gridPosition("A", 1))
        assertEquals(1 to 8, gridPosition("A", 7))   // la columna 7 es el pasillo central
    }

    @Test
    fun `reads the showtimes of the seed`() {
        val showtimes = transaction(database) { ShowtimesTable.selectAll().limit(1).toList() }
        assertEquals(1, showtimes.size)
        transaction(database) { HallsTable.selectAll().where { HallsTable.id eq showtimes.single()[ShowtimesTable.hallId] }.single() }
    }

    @Test
    fun `joins a showtime with its movie, its hall and its cinema`() {
        val row = transaction(database) {
            (ShowtimesTable innerJoin MoviesTable innerJoin HallsTable innerJoin CinemasTable)
                .selectAll().where { ShowtimesTable.hallId eq SEED_HALL_ID }.limit(1).single()
        }
        assertEquals(SEED_HALL_CINEMA, row[CinemasTable.name])
        assertEquals("Sala 1", row[HallsTable.name])
        assertTrue(row[MoviesTable.title].isNotBlank())
        assertTrue(row[MoviesTable.posterUrl].startsWith("https://"))
    }
}
