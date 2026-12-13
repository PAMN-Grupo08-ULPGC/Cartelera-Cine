package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val updatedAtFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

/** Hora de la última actualización, con segundos porque el refresco es de 30 s. */
fun formatUpdatedAt(instant: Instant, zone: ZoneId): String =
    instant.atZone(zone).format(updatedAtFormatter)
