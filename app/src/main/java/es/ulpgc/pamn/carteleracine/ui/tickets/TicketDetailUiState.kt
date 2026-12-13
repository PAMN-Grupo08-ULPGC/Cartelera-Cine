package es.ulpgc.pamn.carteleracine.ui.tickets

import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket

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
)
