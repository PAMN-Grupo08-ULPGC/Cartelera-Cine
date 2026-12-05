package es.ulpgc.pamn.carteleracine.ui.account

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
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
    AlertDialog(
        onDismissRequest = { if (!isLoggingOut) onDismiss() },
        title = { Text(stringResource(R.string.account_title)) },
        text = { Text(stringResource(R.string.account_subtitle)) },
        confirmButton = {
            Button(onClick = onLogout, enabled = !isLoggingOut, modifier = Modifier.heightIn(min = 48.dp)) {
                if (isLoggingOut) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(stringResource(R.string.account_logout))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoggingOut) { Text(stringResource(R.string.back)) }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun AccountDialogPreview() = CarteleraCineTheme {
    AccountDialogContent(isLoggingOut = false, onDismiss = {}, onLogout = {})
}
