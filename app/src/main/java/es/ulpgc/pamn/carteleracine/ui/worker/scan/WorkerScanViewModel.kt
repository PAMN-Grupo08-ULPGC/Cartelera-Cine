package es.ulpgc.pamn.carteleracine.ui.worker.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.validation.TicketValidationRepository
import es.ulpgc.pamn.carteleracine.data.validation.ValidationError
import es.ulpgc.pamn.carteleracine.data.validation.ValidationOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Navegación que la pantalla consume una sola vez. */
enum class ScanNavigation { LOGIN, ROLE_HOME }

class WorkerScanViewModel(
    private val repository: TicketValidationRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(WorkerScanUiState())
    val uiState: StateFlow<WorkerScanUiState> = _uiState.asStateFlow()

    private val _navigation = MutableStateFlow<ScanNavigation?>(null)
    val navigation: StateFlow<ScanNavigation?> = _navigation.asStateFlow()

    private var lastQrCode: String? = null

    fun onPermission(permission: CameraPermission) {
        _uiState.update { it.copy(permission = permission) }
    }

    /** Una lectura nueva; se ignora si ya se está validando o hay un resultado. */
    fun onQrDetected(raw: String) {
        if (raw.isBlank() || _uiState.value.phase != ScanPhase.SCANNING) return
        lastQrCode = raw
        _uiState.update { it.copy(phase = ScanPhase.VALIDATING) }
        viewModelScope.launch {
            when (val outcome = repository.validate(raw)) {
                is ValidationOutcome.Valid ->
                    _uiState.update { it.copy(phase = ScanPhase.VALID, ticket = outcome.ticket) }
                is ValidationOutcome.Rejected ->
                    _uiState.update { it.copy(phase = ScanPhase.REJECTED, rejection = outcome.reason) }
                is ValidationOutcome.Failed -> onFailed(outcome.error)
            }
        }
    }

    fun retry() {
        val qr = lastQrCode ?: return
        _uiState.update { it.copy(phase = ScanPhase.SCANNING, error = null) }
        onQrDetected(qr)
    }

    fun scanAnother() {
        lastQrCode = null
        _uiState.update {
            it.copy(phase = ScanPhase.SCANNING, ticket = null, rejection = null, error = null)
        }
    }

    fun consumeNavigation() {
        _navigation.value = null
    }

    private fun onFailed(error: ValidationError) {
        val destination = when (error) {
            ValidationError.UNAUTHORIZED -> ScanNavigation.LOGIN
            ValidationError.FORBIDDEN -> ScanNavigation.ROLE_HOME
            else -> null
        }
        if (destination == null) {
            _uiState.update { it.copy(phase = ScanPhase.ERROR, error = error) }
        } else {
            _uiState.update { it.copy(phase = ScanPhase.SCANNING) }
            _navigation.value = destination
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as CarteleraApplication
                WorkerScanViewModel(app.container.ticketValidationRepository)
            }
        }
    }
}
