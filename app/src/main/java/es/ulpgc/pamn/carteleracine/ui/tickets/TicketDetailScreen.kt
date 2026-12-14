package es.ulpgc.pamn.carteleracine.ui.tickets

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Spacer
import es.ulpgc.pamn.carteleracine.ui.components.Pill
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import es.ulpgc.pamn.carteleracine.ui.components.AppTopBar
import es.ulpgc.pamn.carteleracine.ui.components.LoadingState
import es.ulpgc.pamn.carteleracine.ui.components.MessageState
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton
import kotlinx.coroutines.launch

const val TICKET_DETAIL_QR_TAG = "ticket-detail-qr"
const val TICKET_REMINDER_SWITCH_TAG = "ticket-reminder-switch"

@Composable
fun TicketDetailScreen(
    onBack: () -> Unit,
    onLoginRequired: () -> Unit,
    onRoleHome: () -> Unit,
    viewModel: TicketDetailViewModel = viewModel(factory = TicketDetailViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val shareImage = remember(context) { TicketShareImage(context) }
    val scope = rememberCoroutineScope()
    DisposableEffect(uiState.ticket?.id) {
        val ticketId = uiState.ticket?.id
        onDispose { if (ticketId != null) shareImage.delete(ticketId) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermission() }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(uiState.navigation) {
        when (uiState.navigation) {
            TicketsNavigation.Login -> { onLoginRequired(); viewModel.consumeNavigation() }
            TicketsNavigation.RoleHome -> { onRoleHome(); viewModel.consumeNavigation() }
            else -> Unit
        }
    }
    Box(Modifier.fillMaxSize()) {
        TicketDetailContent(
            uiState = uiState,
            onBack = onBack,
            onRetry = viewModel::retry,
            onReminderChange = viewModel::onReminderChange,
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            },
            onShare = viewModel::onShareClick,
            onShareDismiss = viewModel::onShareDismissed,
        )
        val ticketToShare = uiState.ticket
        if (uiState.isSharing && ticketToShare != null) {
            TicketShareCapture(ticket = ticketToShare, request = true) { image ->
                scope.launch {
                    try {
                        val file = shareImage.write(image, ticketToShare.id)
                        context.startActivity(shareTicketIntent(context, file))
                        viewModel.onShareFinished()
                    } catch (error: Exception) {
                        viewModel.onShareError()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketDetailContent(
    uiState: TicketDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onReminderChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onShare: () -> Unit,
    onShareDismiss: () -> Unit,
) {
    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(R.string.ticket_detail_title), onBack = onBack)
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (uiState.status) {
                TicketDetailStatus.LOADING -> LoadingState(
                    label = stringResource(R.string.loading),
                    modifier = Modifier.testTag(TICKETS_LOADING_TAG),
                )
                TicketDetailStatus.ERROR -> MessageState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(uiState.error.messageRes()),
                    actionLabel = stringResource(R.string.tickets_retry),
                    onAction = onRetry,
                    modifier = Modifier.testTag(TICKETS_MESSAGE_TAG),
                )
                TicketDetailStatus.CONTENT -> TicketBody(
                    uiState = uiState,
                    onReminderChange = onReminderChange,
                    onOpenSettings = onOpenSettings,
                    onShare = onShare,
                    onShareDismiss = onShareDismiss,
                )
            }
        }
    }
}

@Composable
private fun TicketBody(
    uiState: TicketDetailUiState,
    onReminderChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onShare: () -> Unit,
    onShareDismiss: () -> Unit,
) {
    val ticket = uiState.ticket ?: return
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // La entrada como tarjeta, igual que en el prototipo 09
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val isUsed = ticket.status == TicketStatus.USED
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill(
                        text = statusLabel(ticket.status),
                        contentColor = if (isUsed) colors.onSurfaceVariant else colors.tertiary,
                        containerColor = if (isUsed) colors.surfaceContainerHighest else colors.tertiaryContainer,
                    )
                    Spacer(Modifier.weight(1f))
                    // Leída del móvil: se puede enseñar aunque no haya conexión (prototipo 09)
                    if (uiState.fromCache) Pill(stringResource(R.string.ticket_available_offline))
                }
                Text(ticket.movieTitle, style = MaterialTheme.typography.headlineSmall)
                Row {
                    TicketField(stringResource(R.string.ticket_field_cinema), ticket.cinemaName, Modifier.weight(1f))
                    TicketField(stringResource(R.string.ticket_field_hall), ticket.hallName, Modifier.weight(1f))
                }
                Row {
                    TicketField(stringResource(R.string.ticket_field_session), formatSession(ticket.startsAt),
                        Modifier.weight(1f), highlight = true)
                    TicketField(
                        stringResource(R.string.ticket_field_seat),
                        stringResource(R.string.ticket_seat, ticket.seat.row, ticket.seat.number),
                        Modifier.weight(1f),
                    )
                }
                ticket.usedAt?.let {
                    Text(
                        stringResource(R.string.ticket_used_on, formatSession(it)),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                DashedDivider()
                // El QR siempre sobre blanco para que se pueda leer
                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    QrCodeView(
                        content = ticket.qrCode,
                        contentDescription = stringResource(R.string.ticket_qr_description),
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.large)
                            .background(Color.White)
                            .padding(12.dp)
                            .size(220.dp)
                            .testTag(TICKET_DETAIL_QR_TAG),
                    )
                }
                Text(
                    stringResource(R.string.ticket_qr_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ReminderSection(uiState, onReminderChange, onOpenSettings)
            }
        }
        ShareSection(uiState, onShare, onShareDismiss)
    }
}

/** Dato de la entrada con su etiqueta encima. */
@Composable
private fun TicketField(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Column(modifier.padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

/** Línea troquelada entre los datos y el QR. */
@Composable
private fun DashedDivider() {
    val color = MaterialTheme.colorScheme.outline
    Canvas(Modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
        )
    }
}

@Composable
private fun ReminderSection(
    uiState: TicketDetailUiState,
    onReminderChange: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.ticket_reminder_label),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        Switch(
            checked = uiState.reminderEnabled,
            onCheckedChange = onReminderChange,
            enabled = uiState.canRemind && !uiState.isReminderSaving,
            modifier = Modifier.testTag(TICKET_REMINDER_SWITCH_TAG),
        )
    }
    if (!uiState.canRemind) {
        Text(
            text = stringResource(R.string.ticket_reminder_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (!uiState.notificationsAllowed) {
        Text(
            text = stringResource(R.string.ticket_reminder_permission),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onOpenSettings) {
            Text(stringResource(R.string.ticket_reminder_open_settings))
        }
    }
}

@Composable
private fun ShareSection(
    uiState: TicketDetailUiState,
    onShare: () -> Unit,
    onShareDismiss: () -> Unit,
) {
    PrimaryButton(
        text = stringResource(R.string.ticket_share),
        onClick = onShare,
        enabled = uiState.canShare,
        loading = uiState.isSharing,
        icon = Icons.Outlined.Share,
        modifier = Modifier.fillMaxWidth(),
    )
    if (!uiState.canShare) {
        Text(
            text = stringResource(R.string.ticket_share_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (uiState.isSharing) {
        Text(
            text = stringResource(R.string.ticket_share_preparing),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (uiState.shareError) {
        Text(
            text = stringResource(R.string.ticket_share_error),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = { onShareDismiss(); onShare() }) {
            Text(stringResource(R.string.retry))
        }
    }
}
