package es.ulpgc.pamn.carteleracine.ui.tickets

import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket

enum class TicketsTab { UPCOMING, HISTORY }
enum class TicketListStatus { LOADING, CONTENT, EMPTY, OFFLINE, ERROR }
enum class PurchaseListStatus { LOADING, CONTENT, EMPTY, ERROR }
enum class TicketsUiError { NETWORK, NOT_FOUND, UNEXPECTED }

/** Navegación de un solo uso que pide el ViewModel. */
sealed interface TicketsNavigation {
    data object Login : TicketsNavigation
    data object RoleHome : TicketsNavigation
    data class TicketDetail(val ticketId: String) : TicketsNavigation
}

data class TicketListState(
    val status: TicketListStatus = TicketListStatus.LOADING,
    val tickets: List<Ticket> = emptyList(),
    val fromCache: Boolean = false,
    val error: TicketsUiError? = null,
)

data class PurchaseListState(
    val status: PurchaseListStatus = PurchaseListStatus.LOADING,
    val purchases: List<Purchase> = emptyList(),
    val error: TicketsUiError? = null,
)

data class MyTicketsUiState(
    val tab: TicketsTab = TicketsTab.UPCOMING,
    val upcoming: TicketListState = TicketListState(),
    /** `null` mientras no se haya abierto la pestaña: se carga la primera vez. */
    val history: PurchaseListState? = null,
    val expandedPurchaseId: String? = null,
    val navigation: TicketsNavigation? = null,
)
