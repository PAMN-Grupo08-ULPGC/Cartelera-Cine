package es.ulpgc.pamn.carteleracine.backend.catalog

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

/** Tabla showtimes de V1. movieId aún no referencia MoviesTable: la crea Alejandro con la cartelera. */
object ShowtimesTable : Table("showtimes") {
    val id = javaUUID("id")
    val movieId = javaUUID("movie_id")
    val hallId = javaUUID("hall_id").references(HallsTable.id)
    val startsAt = timestampWithTimeZone("starts_at")
    val priceCents = integer("price_cents")
    override val primaryKey = PrimaryKey(id)
}
