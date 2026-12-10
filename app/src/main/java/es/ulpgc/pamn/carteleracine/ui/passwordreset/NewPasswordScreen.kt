package es.ulpgc.pamn.carteleracine.ui.passwordreset

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import es.ulpgc.pamn.carteleracine.ui.auth.PasswordField
import es.ulpgc.pamn.carteleracine.ui.auth.message
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/**
 * Segundo paso de la recuperación: código y contraseña nueva.
 * [linkCode] es el código que traía el enlace del correo; al usarlo se avisa con [onLinkCodeConsumed].
 */
@Composable
fun NewPasswordScreen(
    linkCode: String?,
    onLinkCodeConsumed: () -> Unit,
    onPasswordChanged: () -> Unit,
    onRequestAnother: () -> Unit,
    onBack: () -> Unit,
    viewModel: NewPasswordViewModel = viewModel(factory = NewPasswordViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(linkCode) {
        if (linkCode != null) {
            viewModel.onCodeChange(linkCode)
            onLinkCodeConsumed()
        }
    }
    LaunchedEffect(uiState.isChanged) {
        if (uiState.isChanged) {
            viewModel.onChangeHandled()       // consumido: no se repite al girar la pantalla
            onPasswordChanged()
        }
    }
    NewPasswordContent(uiState, viewModel::onCodeChange, viewModel::onPasswordChange,
        viewModel::onRepeatedPasswordChange, viewModel::submit, onRequestAnother, onBack)
}

@Composable
fun NewPasswordContent(
    uiState: NewPasswordUiState,
    onCodeChange: (String) -> Unit, onPasswordChange: (String) -> Unit, onRepeatedChange: (String) -> Unit,
    onSubmit: () -> Unit, onRequestAnother: () -> Unit, onBack: () -> Unit,
) {
    ResetFormScaffold(title = stringResource(R.string.reset_new_title), onBack = onBack) {
        Text(stringResource(R.string.reset_new_subtitle), style = MaterialTheme.typography.bodyMedium)
        CodeField(uiState.code, onCodeChange, uiState.codeError)
        PasswordField(uiState.password, onPasswordChange, uiState.passwordError,
            hint = stringResource(R.string.register_password_hint),
            label = stringResource(R.string.reset_new_password), imeAction = ImeAction.Next)
        PasswordField(uiState.repeatedPassword, onRepeatedChange, uiState.repeatedPasswordError,
            label = stringResource(R.string.reset_new_repeat), onDone = onSubmit)
        uiState.formError?.let { ResetError(it.message()) }
        SubmitButton(stringResource(R.string.reset_new_submit), uiState.isSubmitting, onSubmit)
        if (uiState.formError == NewPasswordError.INVALID_CODE) {
            OutlinedButton(onClick = onRequestAnother, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.reset_new_request_another))
            }
        }
    }
}

@Composable
private fun CodeField(value: String, onValueChange: (String) -> Unit, error: InputError?) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.reset_new_code)) },
        isError = error != null,
        supportingText = error?.let { { Text(it.message()) } },
        singleLine = true,
        // Teclado de contraseña: no autocorrige el código ni lo aprende
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
    )
}

@Composable
private fun NewPasswordError.message() = stringResource(
    when (this) {
        NewPasswordError.INVALID_CODE -> R.string.reset_new_invalid_code
        NewPasswordError.NETWORK -> R.string.error_network
        NewPasswordError.UNEXPECTED -> R.string.error_unexpected
    }
)

@Composable
private fun NewPasswordPreview(uiState: NewPasswordUiState) = CarteleraCineTheme {
    NewPasswordContent(uiState, {}, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, name = "Vacía")
@Composable
private fun NewPasswordEmptyPreview() = NewPasswordPreview(NewPasswordUiState())

@Preview(showBackground = true, name = "Con errores")
@Composable
private fun NewPasswordErrorsPreview() = NewPasswordPreview(
    NewPasswordUiState(password = "corta", repeatedPassword = "otra",
        codeError = InputError.REQUIRED, passwordError = InputError.TOO_SHORT,
        repeatedPasswordError = InputError.MISMATCH)
)

@Preview(showBackground = true, name = "Enviando")
@Composable
private fun NewPasswordSubmittingPreview() = NewPasswordPreview(
    NewPasswordUiState(code = "abc123", password = "nueva-clave", repeatedPassword = "nueva-clave", isSubmitting = true)
)

@Preview(showBackground = true, name = "Código no válido")
@Composable
private fun NewPasswordInvalidCodePreview() = NewPasswordPreview(
    NewPasswordUiState(code = "abc123", formError = NewPasswordError.INVALID_CODE)
)
