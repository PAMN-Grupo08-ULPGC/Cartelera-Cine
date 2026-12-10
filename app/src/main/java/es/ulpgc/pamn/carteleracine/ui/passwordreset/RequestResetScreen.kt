package es.ulpgc.pamn.carteleracine.ui.passwordreset

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.ui.auth.EmailField
import es.ulpgc.pamn.carteleracine.ui.auth.InputError
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/** Primer paso de la recuperación: escribir el correo. */
@Composable
fun RequestResetScreen(
    onBack: () -> Unit,
    onEnterCode: () -> Unit,
    viewModel: RequestResetViewModel = viewModel(factory = RequestResetViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    RequestResetContent(uiState, viewModel::onEmailChange, viewModel::submit, onEnterCode, onBack)
}

@Composable
fun RequestResetContent(
    uiState: RequestResetUiState,
    onEmailChange: (String) -> Unit, onSubmit: () -> Unit, onEnterCode: () -> Unit, onBack: () -> Unit,
) {
    ResetFormScaffold(title = stringResource(R.string.reset_request_title), onBack = onBack) {
        Text(stringResource(R.string.reset_request_subtitle), style = MaterialTheme.typography.bodyMedium)
        EmailField(uiState.email, onEmailChange, uiState.emailError)
        uiState.formError?.let { error ->
            ResetError(
                stringResource(
                    if (error == RequestResetError.NETWORK) R.string.error_network else R.string.error_unexpected
                )
            )
        }
        if (uiState.isSent) ResetNotice(stringResource(R.string.reset_request_sent))
        SubmitButton(stringResource(R.string.reset_request_submit), uiState.isSubmitting, onSubmit)
        OutlinedButton(onClick = onEnterCode, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.reset_request_have_code))
        }
    }
}

@Composable
private fun RequestResetPreview(uiState: RequestResetUiState) = CarteleraCineTheme {
    RequestResetContent(uiState, {}, {}, {}, {})
}

@Preview(showBackground = true, name = "Vacía")
@Composable
private fun RequestResetEmptyPreview() = RequestResetPreview(RequestResetUiState())

@Preview(showBackground = true, name = "Correo mal escrito")
@Composable
private fun RequestResetInvalidPreview() = RequestResetPreview(
    RequestResetUiState(email = "ana@correo", emailError = InputError.INVALID_EMAIL)
)

@Preview(showBackground = true, name = "Enviado")
@Composable
private fun RequestResetSentPreview() = RequestResetPreview(
    RequestResetUiState(email = "ana@correo.com", isSent = true)
)

@Preview(showBackground = true, name = "Sin conexión")
@Composable
private fun RequestResetOfflinePreview() = RequestResetPreview(
    RequestResetUiState(email = "ana@correo.com", formError = RequestResetError.NETWORK)
)
