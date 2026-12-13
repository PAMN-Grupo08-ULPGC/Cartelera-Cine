package es.ulpgc.pamn.carteleracine.ui.register

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.ui.auth.EmailField
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import es.ulpgc.pamn.carteleracine.ui.auth.PasswordField
import es.ulpgc.pamn.carteleracine.ui.auth.message
import es.ulpgc.pamn.carteleracine.ui.components.AppTextField
import es.ulpgc.pamn.carteleracine.ui.components.AppTopBar
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/** Registro de cliente (spec app 001). No navega: avisa a quien la muestra con los callbacks. */
@Composable
fun RegisterScreen(
    onRegistered: () -> Unit,
    onGoToLogin: () -> Unit,
    viewModel: RegisterViewModel = viewModel(factory = RegisterViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.isRegistered) {
        if (uiState.isRegistered) {
            onRegistered()
            viewModel.onRegisteredHandled()   // consumido: no se repite al girar la pantalla
        }
    }
    RegisterContent(uiState, viewModel::onNameChange, viewModel::onEmailChange, viewModel::onPasswordChange,
        viewModel::submit, onGoToLogin)
}

@Composable
fun RegisterContent(
    uiState: RegisterUiState,
    onNameChange: (String) -> Unit, onEmailChange: (String) -> Unit, onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit, onGoToLogin: () -> Unit,
) {
    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(R.string.register_title), onBack = onGoToLogin)
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.register_subtitle), style = MaterialTheme.typography.bodyMedium)
            NameField(uiState.name, onNameChange, uiState.nameError)
            EmailField(uiState.email, onEmailChange, uiState.emailError)
            PasswordField(uiState.password, onPasswordChange, uiState.passwordError,
                hint = stringResource(R.string.register_password_hint), onDone = onSubmit)
            uiState.formError?.let { error ->
                Text(error.message(), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            PrimaryButton(
                text = stringResource(R.string.register_submit),
                onClick = onSubmit,
                enabled = !uiState.isSubmitting,
                loading = uiState.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = onGoToLogin, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.register_go_to_login))
            }
        }
    }
}

@Composable
private fun NameField(value: String, onValueChange: (String) -> Unit, error: InputError?) {
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(R.string.field_name),
        placeholder = stringResource(R.string.field_name_placeholder),
        leadingIcon = Icons.Outlined.Person,
        isError = error != null,
        supportingText = error?.message(),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Next,
        ),
    )
}

@Composable
private fun RegisterFormError.message() = stringResource(
    when (this) {
        RegisterFormError.NETWORK -> R.string.error_network
        RegisterFormError.UNEXPECTED -> R.string.error_unexpected
    }
)

@Composable
private fun RegisterPreview(uiState: RegisterUiState) = CarteleraCineTheme {
    RegisterContent(uiState, {}, {}, {}, {}, {})
}

@Preview(showBackground = true, name = "Vacía")
@Composable
private fun RegisterEmptyPreview() = RegisterPreview(RegisterUiState())

@Preview(showBackground = true, name = "Con errores")
@Composable
private fun RegisterErrorsPreview() = RegisterPreview(
    RegisterUiState(
        name = " ", email = "ana@correo.com", password = "1234567",
        nameError = InputError.REQUIRED, emailError = InputError.EMAIL_TAKEN, passwordError = InputError.TOO_SHORT,
    )
)

@Preview(showBackground = true, name = "Enviando")
@Composable
private fun RegisterSubmittingPreview() = RegisterPreview(
    RegisterUiState(name = "Ana", email = "ana@correo.com", password = "secreta123", isSubmitting = true)
)
