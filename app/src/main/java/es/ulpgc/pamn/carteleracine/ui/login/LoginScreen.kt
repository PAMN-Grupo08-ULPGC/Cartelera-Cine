package es.ulpgc.pamn.carteleracine.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.ui.auth.EmailField
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import es.ulpgc.pamn.carteleracine.ui.auth.PasswordField
import es.ulpgc.pamn.carteleracine.ui.components.OutlinedActionButton
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/** Inicio de sesión (spec app 001). No navega: avisa a quien la muestra con los callbacks. */
@Composable
fun LoginScreen(
    onLoggedIn: (Role) -> Unit,
    onGoToRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    onContinueAsGuest: () -> Unit,
    hasChangedPassword: Boolean = false,      // se viene de recuperar la contraseña
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.loggedInRole) {
        uiState.loggedInRole?.let { role ->
            onLoggedIn(role)
            viewModel.onLoginHandled()        // consumido: no se repite al girar la pantalla
        }
    }
    LoginContent(
        uiState = uiState,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onSubmit = viewModel::submit,
        onGoToRegister = onGoToRegister,
        onForgotPassword = onForgotPassword,
        onContinueAsGuest = onContinueAsGuest,
        hasChangedPassword = hasChangedPassword,
    )
}

@Composable
fun LoginContent(
    uiState: LoginUiState,
    onEmailChange: (String) -> Unit, onPasswordChange: (String) -> Unit, onSubmit: () -> Unit,
    onGoToRegister: () -> Unit, onForgotPassword: () -> Unit, onContinueAsGuest: () -> Unit,
    hasChangedPassword: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),  // scroll: fuente grande
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(88.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Movie, contentDescription = null, modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.primary)
        }
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.login_subtitle), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium)
        if (hasChangedPassword) {
            Text(
                stringResource(R.string.login_password_changed), textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        EmailField(uiState.email, onEmailChange, uiState.emailError)
        PasswordField(uiState.password, onPasswordChange, uiState.passwordError, onDone = onSubmit)
        TextButton(onClick = onForgotPassword, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.login_forgot_password))
        }
        uiState.formError?.let { error ->
            Text(
                error.message(), color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },  // TalkBack lo lee al aparecer
            )
        }
        PrimaryButton(
            text = stringResource(R.string.login_submit),
            onClick = onSubmit,
            enabled = !uiState.isSubmitting,
            loading = uiState.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.login_or), style = MaterialTheme.typography.bodySmall)
        OutlinedActionButton(
            text = stringResource(R.string.login_create_account),
            onClick = onGoToRegister,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = onContinueAsGuest) { Text(stringResource(R.string.login_continue_as_guest)) }
    }
}

@Composable
private fun LoginFormError.message() = stringResource(
    when (this) {
        LoginFormError.INVALID_CREDENTIALS -> R.string.login_error_invalid_credentials
        LoginFormError.ADMIN_ACCOUNT -> R.string.login_error_admin_account
        LoginFormError.NETWORK -> R.string.error_network
        LoginFormError.UNEXPECTED -> R.string.error_unexpected
    }
)

@Composable
private fun LoginPreview(uiState: LoginUiState) = CarteleraCineTheme {
    Surface { LoginContent(uiState, {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, name = "Vacía")
@Composable
private fun LoginEmptyPreview() = LoginPreview(LoginUiState())

@Preview(showBackground = true, name = "Con errores")
@Composable
private fun LoginErrorsPreview() = LoginPreview(
    LoginUiState(email = "ana@correo", emailError = InputError.INVALID_EMAIL,
        formError = LoginFormError.INVALID_CREDENTIALS)
)

@Preview(showBackground = true, name = "Enviando")
@Composable
private fun LoginSubmittingPreview() = LoginPreview(
    LoginUiState(email = "ana@correo.com", password = "secreta123", isSubmitting = true)
)
