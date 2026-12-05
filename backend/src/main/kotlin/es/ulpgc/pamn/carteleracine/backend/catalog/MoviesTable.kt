package es.ulpgc.pamn.carteleracine.backend.catalog

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID

/** Tabla movies de V1, con lo que usa la compra: Alejandro la amplía para la cartelera (HU-04, HU-05). */
object MoviesTable : Table("movies") {
    private const val TITLE_MAX_LENGTH = 200

    val id = javaUUID("id")
    val title = varchar("title", TITLE_MAX_LENGTH)
    val posterUrl = text("poster_url")
    override val primaryKey = PrimaryKey(id)
}
