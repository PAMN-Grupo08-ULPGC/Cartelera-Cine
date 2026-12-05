package es.ulpgc.pamn.carteleracine.ui.register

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
import es.ulpgc.pamn.carteleracine.data.remote.isInvalidField
import es.ulpgc.pamn.carteleracine.ui.auth.AuthValidation
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RegisterFormError { NETWORK, UNEXPECTED }

data class RegisterUiState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val nameError: InputError? = null,
    val emailError: InputError? = null,
    val passwordError: InputError? = null,
    val formError: RegisterFormError? = null,
    val isSubmitting: Boolean = false,
    val isRegistered: Boolean = false,      // true: la pantalla avisa con onRegistered y llama a onRegisteredHandled
)

/** Registro de cliente (spec app 001, escenarios 1, 2, 3, 7 y 8). */
class RegisterViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onNameChange(name: String) = _uiState.update { it.copy(name = name, nameError = null, formError = null) }
    fun onEmailChange(email: String) = _uiState.update { it.copy(email = email, emailError = null, formError = null) }
    fun onPasswordChange(password: String) =
        _uiState.update { it.copy(password = password, passwordError = null, formError = null) }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return                              // doble pulsación (escenario 8)
        val nameError = AuthValidation.validateName(state.name)
        val emailError = AuthValidation.validateEmail(state.email)
        val passwordError = AuthValidation.validateNewPassword(state.password)
        if (nameError != null || emailError != null || passwordError != null) {
            _uiState.update { it.copy(nameError = nameError, emailError = emailError, passwordError = passwordError) }
            return                                                  // escenario 2: no se envía nada
        }
        _uiState.update { it.copy(isSubmitting = true, formError = null) }
        viewModelScope.launch {
            val result = authRepository.register(state.name.trim(), state.email.trim(), state.password)
            _uiState.update { it.withResult(result) }
        }
    }

    fun onRegisteredHandled() = _uiState.update { it.copy(isRegistered = false) }

    private fun RegisterUiState.withResult(result: AuthResult): RegisterUiState {
        val done = copy(isSubmitting = false)
        return when (result) {
            is AuthResult.LoggedIn -> done.copy(isRegistered = true)
            AuthResult.AdminAccount -> done.copy(formError = RegisterFormError.UNEXPECTED)   // el registro solo crea clientes
            is AuthResult.Failed -> done.withError(result.error)
        }
    }

    private fun RegisterUiState.withError(error: ApiError) = when {
        error is ApiError.Problem && error.type == ProblemTypes.EMAIL_ALREADY_REGISTERED ->
            copy(emailError = InputError.EMAIL_TAKEN)
        error is ApiError.Problem && error.type == ProblemTypes.VALIDATION_FAILED && error.fieldErrors.isNotEmpty() ->
            copy(
                nameError = InputError.INVALID.takeIf { error.isInvalidField("name") },
                emailError = InputError.INVALID_EMAIL.takeIf { error.isInvalidField("email") },
                passwordError = InputError.INVALID.takeIf { error.isInvalidField("password") },
            )
        error is ApiError.Network -> copy(formError = RegisterFormError.NETWORK)
        else -> copy(formError = RegisterFormError.UNEXPECTED)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                RegisterViewModel(application.container.authRepository)
            }
        }
    }
}
