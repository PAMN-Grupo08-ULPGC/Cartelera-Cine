package es.ulpgc.pamn.carteleracine.ui.passwordreset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.auth.AuthRepository
import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.isInvalidField
import es.ulpgc.pamn.carteleracine.ui.auth.AuthValidation
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RequestResetError { NETWORK, UNEXPECTED }

data class RequestResetUiState(
    val email: String = "",
    val emailError: InputError? = null,
    val formError: RequestResetError? = null,
    val isSubmitting: Boolean = false,
    val isSent: Boolean = false,        // el servidor responde igual exista o no la cuenta
)

/** Pedir el correo de recuperación (spec app 004, escenarios 1, 2, 7 y 8). */
class RequestResetViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(RequestResetUiState())
    val uiState: StateFlow<RequestResetUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) =
        _uiState.update { it.copy(email = email, emailError = null, formError = null, isSent = false) }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return                              // doble pulsación (escenario 8)
        val emailError = AuthValidation.validateEmail(state.email)
        if (emailError != null) {
            _uiState.update { it.copy(emailError = emailError) }
            return                                                  // escenario 2: no se envía nada
        }
        _uiState.update { it.copy(isSubmitting = true, formError = null, isSent = false) }
        viewModelScope.launch {
            val error = authRepository.requestPasswordReset(state.email.trim())
            _uiState.update { it.withResult(error) }
        }
    }

    private fun RequestResetUiState.withResult(error: ApiError?) = when {
        error == null -> copy(isSubmitting = false, isSent = true)
        error.isInvalidField("email") -> copy(isSubmitting = false, emailError = InputError.INVALID_EMAIL)
        error is ApiError.Network -> copy(isSubmitting = false, formError = RequestResetError.NETWORK)
        else -> copy(isSubmitting = false, formError = RequestResetError.UNEXPECTED)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                RequestResetViewModel(application.container.authRepository)
            }
        }
    }
}
