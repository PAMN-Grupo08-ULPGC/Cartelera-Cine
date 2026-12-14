package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.reminders.ReminderPlanner
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import es.ulpgc.pamn.carteleracine.data.tickets.TicketRepository
import es.ulpgc.pamn.carteleracine.data.tickets.TicketResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

/** Detalle de una entrada con su QR (spec app 004) y el aviso previo (spec 007). */
class TicketDetailViewModel(
    private val ticketId: String,
    private val repository: TicketRepository,
    private val planner: ReminderPlanner,
    private val notificationsAllowed: () -> Boolean = { true },
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TicketDetailUiState())
    val uiState: StateFlow<TicketDetailUiState> = _uiState.asStateFlow()

    init { load() }

    fun retry() = load()

    fun consumeNavigation() = _uiState.update { it.copy(navigation = null) }

    /** Tras responder a la petición de permiso, actualiza lo que ve la pantalla. */
    fun refreshPermission() =
        _uiState.update { it.copy(notificationsAllowed = notificationsAllowed()) }

    /** Prepara la imagen para compartir; la pantalla la genera y abre el selector. */
    fun onShareClick() {
        if (!_uiState.value.canShare) return
        _uiState.update { it.copy(isSharing = true, shareError = false) }
    }

    fun onShareFinished() = _uiState.update { it.copy(isSharing = false) }

    fun onShareError() = _uiState.update { it.copy(isSharing = false, shareError = true) }

    fun onShareDismissed() = _uiState.update { it.copy(shareError = false) }

    /** Guarda la preferencia y reprograma; sin permiso el programador no crea nada. */
    fun onReminderChange(enabled: Boolean) {
        val ticket = _uiState.value.ticket ?: return
        if (!_uiState.value.canRemind) return
        viewModelScope.launch {
            _uiState.update { it.copy(isReminderSaving = true) }
            repository.setReminder(ticket.id, enabled)
            planner.sync(repository.cachedTickets()) { id -> repository.isReminderEnabled(id) }
            _uiState.update { it.copy(reminderEnabled = enabled, isReminderSaving = false) }
        }
    }

    private fun load() {
        _uiState.update { it.copy(status = TicketDetailStatus.LOADING, error = null) }
        viewModelScope.launch {
            when (val result = repository.findTicket(ticketId)) {
                is TicketResult.Loaded -> {
                    val ticket = result.ticket
                    _uiState.update {
                        it.copy(
                            status = TicketDetailStatus.CONTENT,
                            ticket = ticket,
                            fromCache = result.fromCache,
                            error = null,
                            reminderEnabled = repository.isReminderEnabled(ticket.id),
                            canRemind = canRemind(ticket),
                            notificationsAllowed = notificationsAllowed(),
                        )
                    }
                }
                is TicketResult.Failed -> _uiState.update {
                    it.copy(
                        status = TicketDetailStatus.ERROR,
                        error = result.error.toUiError(),
                        navigation = result.error.toNavigation() ?: it.navigation,
                    )
                }
            }
        }
    }

    /** Solo se puede avisar de entradas válidas de sesiones que no han empezado. */
    private fun canRemind(ticket: Ticket): Boolean {
        val start = runCatching { Instant.parse(ticket.startsAt) }.getOrNull() ?: return false
        return ticket.status == TicketStatus.VALID && start.isAfter(now())
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application =
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                val ticketId = checkNotNull(createSavedStateHandle().get<String>("ticketId"))
                TicketDetailViewModel(
                    ticketId = ticketId,
                    repository = application.container.ticketRepository,
                    planner = application.container.reminderPlanner,
                    notificationsAllowed = {
                        NotificationManagerCompat.from(application).areNotificationsEnabled()
                    },
                )
            }
        }
    }
}
