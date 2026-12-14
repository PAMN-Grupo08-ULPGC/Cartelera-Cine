package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.tickets.PurchasesResult
import es.ulpgc.pamn.carteleracine.data.tickets.TicketError
import es.ulpgc.pamn.carteleracine.data.tickets.TicketRepository
import es.ulpgc.pamn.carteleracine.data.tickets.TicketsResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Mis entradas e historial (spec app 004). */
class MyTicketsViewModel(private val repository: TicketRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(MyTicketsUiState())
    val uiState: StateFlow<MyTicketsUiState> = _uiState.asStateFlow()

    init { loadUpcoming() }

    fun selectTab(tab: TicketsTab) {
        _uiState.update { it.copy(tab = tab) }
        if (tab == TicketsTab.HISTORY && _uiState.value.history == null) loadHistory()
    }

    fun retryUpcoming() = loadUpcoming()

    fun retryHistory() = loadHistory()

    fun togglePurchase(id: String) = _uiState.update {
        it.copy(expandedPurchaseId = if (it.expandedPurchaseId == id) null else id)
    }

    fun onTicketSelected(id: String) = _uiState.update {
        it.copy(navigation = TicketsNavigation.TicketDetail(id))
    }

    fun consumeNavigation() = _uiState.update { it.copy(navigation = null) }

    private fun loadUpcoming() {
        _uiState.update { it.copy(upcoming = it.upcoming.copy(status = TicketListStatus.LOADING, error = null)) }
        viewModelScope.launch {
            when (val result = repository.loadUpcoming()) {
                is TicketsResult.Loaded -> _uiState.update {
                    it.copy(
                        upcoming = TicketListState(
                            status = when {
                                result.tickets.isEmpty() -> TicketListStatus.EMPTY
                                result.fromCache -> TicketListStatus.OFFLINE
                                else -> TicketListStatus.CONTENT
                            },
                            tickets = result.tickets,
                            fromCache = result.fromCache,
                        ),
                    )
                }
                is TicketsResult.Failed -> _uiState.update { applyUpcomingError(it, result.error) }
            }
        }
    }

    private fun loadHistory() {
        _uiState.update { it.copy(history = PurchaseListState(status = PurchaseListStatus.LOADING)) }
        viewModelScope.launch {
            when (val result = repository.loadPurchases()) {
                is PurchasesResult.Loaded -> _uiState.update {
                    it.copy(
                        history = PurchaseListState(
                            status = if (result.purchases.isEmpty()) PurchaseListStatus.EMPTY
                            else PurchaseListStatus.CONTENT,
                            purchases = result.purchases,
                        ),
                    )
                }
                is PurchasesResult.Failed -> _uiState.update {
                    it.copy(
                        history = PurchaseListState(
                            status = PurchaseListStatus.ERROR,
                            error = result.error.toUiError(),
                        ),
                        navigation = result.error.toNavigation() ?: it.navigation,
                    )
                }
            }
        }
    }

    private fun applyUpcomingError(state: MyTicketsUiState, error: TicketError) = state.copy(
        upcoming = state.upcoming.copy(status = TicketListStatus.ERROR, error = error.toUiError()),
        navigation = error.toNavigation() ?: state.navigation,
    )

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application =
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                MyTicketsViewModel(application.container.ticketRepository)
            }
        }
    }
}

internal fun TicketError.toUiError(): TicketsUiError = when (this) {
    TicketError.NETWORK -> TicketsUiError.NETWORK
    TicketError.NOT_FOUND -> TicketsUiError.NOT_FOUND
    else -> TicketsUiError.UNEXPECTED
}

internal fun TicketError.toNavigation(): TicketsNavigation? = when (this) {
    TicketError.UNAUTHORIZED -> TicketsNavigation.Login
    TicketError.FORBIDDEN -> TicketsNavigation.RoleHome
    else -> null
}
