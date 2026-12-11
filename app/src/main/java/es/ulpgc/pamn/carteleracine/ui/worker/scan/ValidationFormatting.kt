package es.ulpgc.pamn.carteleracine.ui.worker.scan

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val esES = Locale.forLanguageTag("es-ES")
private val dateTimeFormat = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", esES)

/** Fecha y hora ISO-8601 del contrato en la zona del dispositivo. */
fun formatDateTime(value: String, zone: ZoneId = ZoneId.systemDefault()): String =
    runCatching { Instant.parse(value).atZone(zone).format(dateTimeFormat) }.getOrDefault(value)
