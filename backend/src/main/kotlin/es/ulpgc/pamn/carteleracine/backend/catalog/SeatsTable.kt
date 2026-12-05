package es.ulpgc.pamn.carteleracine.backend.catalog

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID

/** Tabla seats de V1: cada asiento tiene su etiqueta (fila y número) y su posición en la cuadrícula. */
object SeatsTable : Table("seats") {
    private const val ROW_LABEL_MAX_LENGTH = 3

    val id = javaUUID("id")
    val hallId = javaUUID("hall_id").references(HallsTable.id)
    val rowLabel = varchar("row_label", ROW_LABEL_MAX_LENGTH)
    val number = integer("number")
    val gridRow = integer("grid_row")
    val gridColumn = integer("grid_column")
    override val primaryKey = PrimaryKey(id)
}
