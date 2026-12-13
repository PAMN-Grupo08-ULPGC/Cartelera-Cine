package es.ulpgc.pamn.carteleracine.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.ui.components.AppDialog
import es.ulpgc.pamn.carteleracine.ui.components.OutlinedActionButton
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/** Diálogo «Tu cuenta» (prototipo 12, RF-03). No navega: avisa con onLoggedOut. */
@Composable
fun AccountDialog(
    onDismiss: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: AccountViewModel = viewModel(factory = AccountViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.isLoggedOut) {
        if (uiState.isLoggedOut) {
            onLoggedOut()
            viewModel.onLogoutHandled()
        }
    }
    AccountDialogContent(uiState.isLoggingOut, onDismiss, viewModel::logout)
}

@Composable
fun AccountDialogContent(isLoggingOut: Boolean, onDismiss: () -> Unit, onLogout: () -> Unit) {
    AppDialog(
        title = stringResource(R.string.account_title),
        onDismiss = { if (!isLoggingOut) onDismiss() },
    ) {
        Text(stringResource(R.string.account_subtitle))
        PrimaryButton(
            text = stringResource(R.string.account_logout),
            onClick = onLogout,
            enabled = !isLoggingOut,
            loading = isLoggingOut,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedActionButton(
            text = stringResource(R.string.back),
            onClick = onDismiss,
            enabled = !isLoggingOut,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AccountDialogPreview() = CarteleraCineTheme {
    AccountDialogContent(isLoggingOut = false, onDismiss = {}, onLogout = {})
}
