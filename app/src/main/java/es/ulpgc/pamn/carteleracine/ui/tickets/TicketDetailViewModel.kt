package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.tickets.TicketRepository
import es.ulpgc.pamn.carteleracine.data.tickets.TicketResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Detalle de una entrada con su QR (spec app 004). */
class TicketDetailViewModel(
    private val ticketId: String,
    private val repository: TicketRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(TicketDetailUiState())
    val uiState: StateFlow<TicketDetailUiState> = _uiState.asStateFlow()

    init { load() }

    fun retry() = load()

    fun consumeNavigation() = _uiState.update { it.copy(navigation = null) }

    private fun load() {
        _uiState.update { it.copy(status = TicketDetailStatus.LOADING, error = null) }
        viewModelScope.launch {
            when (val result = repository.findTicket(ticketId)) {
                is TicketResult.Loaded -> _uiState.update {
                    it.copy(
                        status = TicketDetailStatus.CONTENT,
                        ticket = result.ticket,
                        fromCache = result.fromCache,
                        error = null,
                    )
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

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application =
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                val ticketId = checkNotNull(createSavedStateHandle().get<String>("ticketId"))
                TicketDetailViewModel(ticketId, application.container.ticketRepository)
            }
        }
    }
}
