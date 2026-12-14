package es.ulpgc.pamn.carteleracine.backend.catalog

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID

/** Tabla movies de V1: datos de la película para la cartelera y el detalle (HU-04, HU-05). */
object MoviesTable : Table("movies") {
    private const val TITLE_MAX_LENGTH = 200
    private const val GENRE_MAX_LENGTH = 50
    private const val AGE_RATING_MAX_LENGTH = 10

    val id = javaUUID("id")
    val title = varchar("title", TITLE_MAX_LENGTH)
    val genre = varchar("genre", GENRE_MAX_LENGTH)
    val durationMinutes = integer("duration_minutes")
    val ageRating = varchar("age_rating", AGE_RATING_MAX_LENGTH)
    val posterUrl = text("poster_url")
    val synopsis = text("synopsis")
    override val primaryKey = PrimaryKey(id)
}
