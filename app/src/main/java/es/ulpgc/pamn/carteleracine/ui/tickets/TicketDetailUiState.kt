package es.ulpgc.pamn.carteleracine.ui.tickets

import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus

enum class TicketDetailStatus { LOADING, CONTENT, ERROR }

data class TicketDetailUiState(
    val status: TicketDetailStatus = TicketDetailStatus.LOADING,
    val ticket: Ticket? = null,
    val fromCache: Boolean = false,
    val error: TicketsUiError? = null,
    val navigation: TicketsNavigation? = null,
    val reminderEnabled: Boolean = true,
    val canRemind: Boolean = false,
    val notificationsAllowed: Boolean = true,
    val isReminderSaving: Boolean = false,
    val isSharing: Boolean = false,
    val shareError: Boolean = false,
) {
    /** Solo se comparte una entrada válida: el QR de una usada ya no sirve. */
    val canShare: Boolean get() = ticket != null && ticket.status == TicketStatus.VALID
}
