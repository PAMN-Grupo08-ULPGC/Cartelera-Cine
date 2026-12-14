package es.ulpgc.pamn.carteleracine.ui.passwordreset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.auth.AuthRepository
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

enum class NewPasswordError { INVALID_CODE, NETWORK, UNEXPECTED }

data class NewPasswordUiState(
    val code: String = "",
    val password: String = "",
    val repeatedPassword: String = "",
    val codeError: InputError? = null,
    val passwordError: InputError? = null,
    val repeatedPasswordError: InputError? = null,
    val formError: NewPasswordError? = null,
    val isSubmitting: Boolean = false,
    val isChanged: Boolean = false,     // true: la pantalla avisa con onPasswordChanged y llama a onChangeHandled
)

/** Poner la contraseña nueva con el código del correo (spec app 004, escenarios 3 a 8). */
class NewPasswordViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(NewPasswordUiState())
    val uiState: StateFlow<NewPasswordUiState> = _uiState.asStateFlow()

    fun onCodeChange(code: String) = _uiState.update { it.copy(code = code, codeError = null, formError = null) }
    fun onPasswordChange(password: String) =
        _uiState.update { it.copy(password = password, passwordError = null, formError = null) }
    fun onRepeatedPasswordChange(password: String) =
        _uiState.update { it.copy(repeatedPassword = password, repeatedPasswordError = null, formError = null) }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return                              // doble pulsación (escenario 8)
        val code = state.code.trim()                                // al pegarlo suelen colarse espacios
        val codeError = if (code.isEmpty()) InputError.REQUIRED else null
        val passwordError = AuthValidation.validateNewPassword(state.password)
        val repeatedError = AuthValidation.validateRepeatedPassword(state.password, state.repeatedPassword)
        if (codeError != null || passwordError != null || repeatedError != null) {
            _uiState.update {
                it.copy(codeError = codeError, passwordError = passwordError, repeatedPasswordError = repeatedError)
            }
            return                                                  // escenario 5: no se envía nada
        }
        _uiState.update { it.copy(isSubmitting = true, formError = null) }
        viewModelScope.launch {
            val error = authRepository.resetPassword(code, state.password)
            _uiState.update { it.withResult(error) }
        }
    }

    /** El cambio ya se ha atendido: se vacía el formulario para no conservar la contraseña (RNF-05). */
    fun onChangeHandled() {
        _uiState.value = NewPasswordUiState()
    }

    private fun NewPasswordUiState.withResult(error: ApiError?): NewPasswordUiState {
        val finished = copy(isSubmitting = false)
        return when {
            error == null -> finished.copy(isChanged = true)
            error is ApiError.Network -> finished.copy(formError = NewPasswordError.NETWORK)
            error.isInvalidField("token") -> finished.copy(codeError = InputError.INVALID)
            error.isInvalidField("newPassword") -> finished.copy(passwordError = InputError.INVALID)
            error is ApiError.Problem && error.type == ProblemTypes.RESET_LINK_INVALID ->
                finished.copy(formError = NewPasswordError.INVALID_CODE)
            else -> finished.copy(formError = NewPasswordError.UNEXPECTED)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                NewPasswordViewModel(application.container.authRepository)
            }
        }
    }
}
