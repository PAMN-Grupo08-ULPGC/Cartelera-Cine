package es.ulpgc.pamn.carteleracine.data.tickets

import es.ulpgc.pamn.carteleracine.data.remote.ApiJson
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File

/**
 * Entradas guardadas en el dispositivo: [upcoming] es la última lista de
 * próximas (lo único que se muestra sin conexión) y [seen] son las entradas
 * vistas en el historial, para poder abrir su detalle.
 */
@Serializable
data class CachedTickets(
    val upcoming: List<Ticket> = emptyList(),
    val seen: List<Ticket> = emptyList(),
    /** Aviso previo por entrada; si falta, está activado por defecto (RF-12). */
    val reminders: Map<String, Boolean> = emptyMap(),
)

interface TicketCache {
    suspend fun load(): CachedTickets?
    suspend fun save(tickets: CachedTickets)
}

/** Misma caché en fichero JSON interno que la cartelera (spec 002). */
class JsonTicketCache(private val file: File) : TicketCache {
    override suspend fun load(): CachedTickets? = withContext(Dispatchers.IO) {
        runCatching { ApiJson.decodeFromString<CachedTickets>(file.readText()) }.getOrNull()
    }

    override suspend fun save(tickets: CachedTickets) = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        file.writeText(ApiJson.encodeToString(tickets))
    }
}
