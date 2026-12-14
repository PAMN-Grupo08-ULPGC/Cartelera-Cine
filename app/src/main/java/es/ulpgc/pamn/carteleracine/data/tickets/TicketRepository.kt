package es.ulpgc.pamn.carteleracine.data.tickets

import es.ulpgc.pamn.carteleracine.data.reminders.ReminderPlanner
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Lo que la lista de próximas devuelve a la pantalla. */
sealed interface TicketsResult {
    data class Loaded(val tickets: List<Ticket>, val fromCache: Boolean) : TicketsResult
    data class Failed(val error: TicketError) : TicketsResult
}

/** Lo que el historial de compras devuelve a la pantalla. */
sealed interface PurchasesResult {
    data class Loaded(val purchases: List<Purchase>) : PurchasesResult
    data class Failed(val error: TicketError) : PurchasesResult
}

/** Lo que el detalle de una entrada devuelve a la pantalla. */
sealed interface TicketResult {
    data class Loaded(val ticket: Ticket, val fromCache: Boolean) : TicketResult
    data class Failed(val error: TicketError) : TicketResult
}

enum class TicketError { NETWORK, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, UNEXPECTED }

class TicketRepository(
    private val api: ApiService,
    private val cache: TicketCache,
    private val planner: ReminderPlanner,
) {
    suspend fun loadUpcoming(): TicketsResult {
        return try {
            val tickets = api.getMyTickets()
            cache.save((cache.load() ?: CachedTickets()).copy(upcoming = tickets))
            schedule(tickets)
            TicketsResult.Loaded(tickets, fromCache = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val mapped = error.toTicketError()
            if (mapped != TicketError.NETWORK) {
                TicketsResult.Failed(mapped)
            } else {
                val cached = cache.load()?.upcoming
                if (cached == null) TicketsResult.Failed(TicketError.NETWORK)
                else {
                    schedule(cached)
                    TicketsResult.Loaded(cached, fromCache = true)
                }
            }
        }
    }

    /** Deja los avisos de sesión coherentes con las entradas que se acaban de cargar. */
    private suspend fun schedule(tickets: List<Ticket>) =
        planner.sync(tickets) { id -> isReminderEnabled(id) }

    suspend fun loadPurchases(): PurchasesResult = try {
        val purchases = api.getMyPurchases()
        val cached = cache.load() ?: CachedTickets()
        val seen = (cached.seen + purchases.flatMap { it.tickets }).distinctBy { it.id }
        cache.save(cached.copy(seen = seen))
        PurchasesResult.Loaded(purchases)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        PurchasesResult.Failed(error.toTicketError())
    }

    suspend fun cachedTicket(id: String): Ticket? = cache.load()?.let { cached ->
        (cached.upcoming + cached.seen).firstOrNull { it.id == id }
    }

    /** Todas las entradas guardadas, para reprogramar los avisos. */
    suspend fun cachedTickets(): List<Ticket> = cache.load()?.let { cached ->
        (cached.upcoming + cached.seen).distinctBy { it.id }
    }.orEmpty()

    /** Aviso previo de una entrada; activo por defecto (RF-12). */
    suspend fun isReminderEnabled(ticketId: String): Boolean =
        cache.load()?.reminders?.get(ticketId) ?: true

    suspend fun setReminder(ticketId: String, enabled: Boolean) {
        val cached = cache.load() ?: CachedTickets()
        cache.save(cached.copy(reminders = cached.reminders + (ticketId to enabled)))
    }

    /** Busca en caché y, si no está, recarga las dos listas una vez. */
    suspend fun findTicket(id: String): TicketResult {
        cachedTicket(id)?.let { return TicketResult.Loaded(it, fromCache = true) }
        val upcoming = loadUpcoming()
        val purchases = loadPurchases()
        cachedTicket(id)?.let { return TicketResult.Loaded(it, fromCache = false) }
        val failure = listOfNotNull(
            (upcoming as? TicketsResult.Failed)?.error,
            (purchases as? PurchasesResult.Failed)?.error,
        ).firstOrNull { it == TicketError.UNAUTHORIZED || it == TicketError.FORBIDDEN }
            ?: (upcoming as? TicketsResult.Failed)?.error
        return failure?.let { TicketResult.Failed(it) } ?: TicketResult.Failed(TicketError.NOT_FOUND)
    }
}

private fun Throwable.toTicketError(): TicketError = when (this) {
    is IOException -> TicketError.NETWORK
    is HttpException -> when (code()) {
        401 -> TicketError.UNAUTHORIZED
        403 -> TicketError.FORBIDDEN
        404 -> TicketError.NOT_FOUND
        else -> TicketError.UNEXPECTED
    }
    else -> TicketError.UNEXPECTED
}
