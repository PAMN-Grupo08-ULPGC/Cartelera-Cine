package es.ulpgc.pamn.carteleracine.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.auth.AuthRepository
import es.ulpgc.pamn.carteleracine.data.auth.AuthResult
import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.remote.isInvalidField
import es.ulpgc.pamn.carteleracine.ui.auth.AuthValidation
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LoginFormError { INVALID_CREDENTIALS, ADMIN_ACCOUNT, NETWORK, UNEXPECTED }

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val emailError: InputError? = null,
    val passwordError: InputError? = null,
    val formError: LoginFormError? = null,
    val isSubmitting: Boolean = false,
    val loggedInRole: Role? = null,         // no nulo: la pantalla avisa con onLoggedIn y llama a onLoginHandled
)

/** Inicio de sesión (spec app 001, escenarios 4 a 8). */
class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) = _uiState.update { it.copy(email = email, emailError = null, formError = null) }
    fun onPasswordChange(password: String) =
        _uiState.update { it.copy(password = password, passwordError = null, formError = null) }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return                              // doble pulsación (escenario 8)
        val emailError = AuthValidation.validateEmail(state.email)
        val passwordError = AuthValidation.validateLoginPassword(state.password)
        if (emailError != null || passwordError != null) {
            _uiState.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        _uiState.update { it.copy(isSubmitting = true, formError = null) }
        viewModelScope.launch {
            val result = authRepository.login(state.email.trim(), state.password)
            _uiState.update { it.withResult(result) }
        }
    }

    fun onLoginHandled() = _uiState.update { it.copy(loggedInRole = null) }

    private fun LoginUiState.withResult(result: AuthResult) = when (result) {
        is AuthResult.LoggedIn -> copy(isSubmitting = false, loggedInRole = result.user.role)
        AuthResult.AdminAccount -> copy(isSubmitting = false, formError = LoginFormError.ADMIN_ACCOUNT)
        is AuthResult.Failed -> result.error.let { error ->
            if (error.isInvalidField("email")) copy(isSubmitting = false, emailError = InputError.INVALID_EMAIL)
            else copy(isSubmitting = false, formError = error.toLoginFormError())
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                LoginViewModel(application.container.authRepository)
            }
        }
    }
}

private fun ApiError.toLoginFormError() = when {
    this is ApiError.Network -> LoginFormError.NETWORK
    this is ApiError.Problem && type == ProblemTypes.INVALID_CREDENTIALS -> LoginFormError.INVALID_CREDENTIALS
    else -> LoginFormError.UNEXPECTED
}
