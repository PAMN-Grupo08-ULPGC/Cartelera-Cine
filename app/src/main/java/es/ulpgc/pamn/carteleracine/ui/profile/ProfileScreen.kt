package es.ulpgc.pamn.carteleracine.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.remote.dto.User
import es.ulpgc.pamn.carteleracine.ui.account.AccountDialog
import es.ulpgc.pamn.carteleracine.ui.components.AppTopBar
import es.ulpgc.pamn.carteleracine.ui.components.OutlinedActionButton
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/** Acceso a una sección desde el perfil. */
data class ProfileLink(val icon: ImageVector, val label: String, val onClick: () -> Unit)

/**
 * Perfil de la cuenta (RF-03): datos del usuario, accesos de su rol y cierre de sesión.
 * El cliente llega desde la barra inferior; el trabajador, desde el escáner (con [onBack]).
 */
@Composable
fun ProfileScreen(
    onUpcomingTickets: () -> Unit,
    onPurchaseHistory: () -> Unit,
    onScan: () -> Unit,
    onOccupancy: () -> Unit,
    onBack: (() -> Unit)? = null,
    viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory),
) {
    val user by viewModel.user.collectAsState()
    var isAccountDialogOpen by remember { mutableStateOf(false) }
    val links = if (user?.role == Role.WORKER) {
        listOf(
            ProfileLink(Icons.Outlined.QrCodeScanner, stringResource(R.string.profile_scan), onScan),
            ProfileLink(Icons.Outlined.Groups, stringResource(R.string.profile_occupancy), onOccupancy),
        )
    } else {
        listOf(
            ProfileLink(Icons.Outlined.ConfirmationNumber, stringResource(R.string.profile_upcoming), onUpcomingTickets),
            ProfileLink(Icons.Outlined.History, stringResource(R.string.profile_history), onPurchaseHistory),
        )
    }
    ProfileContent(user, links, onBack, onLogout = { isAccountDialogOpen = true })
    if (isAccountDialogOpen) {
        // Al cerrar la sesión cambia el rol y la navegación lleva al inicio de sesión
        AccountDialog(onDismiss = { isAccountDialogOpen = false }, onLoggedOut = { isAccountDialogOpen = false })
    }
}

@Composable
fun ProfileContent(user: User?, links: List<ProfileLink>, onBack: (() -> Unit)?, onLogout: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        AppTopBar(title = stringResource(R.string.profile_title), onBack = onBack)
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (user != null) ProfileHeader(user)
            links.forEach { ProfileLinkRow(it) }
            OutlinedActionButton(
                text = stringResource(R.string.account_logout),
                onClick = onLogout,
                icon = Icons.AutoMirrored.Outlined.Logout,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ProfileHeader(user: User) {
    val colors = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = user.name.trim().take(1).uppercase(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onPrimary,
                )
            }
            Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(user.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = stringResource(
                        if (user.role == Role.WORKER) R.string.profile_role_worker else R.string.profile_role_customer,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.clip(CircleShape).background(colors.primaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ProfileLinkRow(link: ProfileLink) {
    Card(
        onClick = link.onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(link.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(link.label, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp).weight(1f))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Preview
@Composable
private fun ProfilePreview() = CarteleraCineTheme {
    ProfileContent(
        user = User("u1", "Ana Pérez", "ana@correo.es", Role.CUSTOMER),
        links = listOf(ProfileLink(Icons.Outlined.History, "Historial de compras") {}),
        onBack = null,
        onLogout = {},
    )
}
