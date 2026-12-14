package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import es.ulpgc.pamn.carteleracine.ui.components.PosterImage
import es.ulpgc.pamn.carteleracine.ui.components.Pill
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import es.ulpgc.pamn.carteleracine.ui.components.AppTopBar
import es.ulpgc.pamn.carteleracine.ui.components.LoadingState
import es.ulpgc.pamn.carteleracine.ui.components.MessageState

const val TICKETS_LOADING_TAG = "tickets-loading"
const val TICKETS_MESSAGE_TAG = "tickets-message"

fun ticketCardTag(id: String) = "ticket-$id"

fun purchaseCardTag(id: String) = "purchase-$id"

@Composable
fun MyTicketsScreen(
    onBack: (() -> Unit)?,
    onTicketSelected: (String) -> Unit,
    onLoginRequired: () -> Unit,
    onRoleHome: () -> Unit,
    onBackToCatalog: () -> Unit,
    initialTab: TicketsTab = TicketsTab.UPCOMING,
    viewModel: MyTicketsViewModel = viewModel(factory = MyTicketsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(initialTab) { viewModel.selectTab(initialTab) }
    LaunchedEffect(uiState.navigation) {
        when (val navigation = uiState.navigation) {
            is TicketsNavigation.TicketDetail -> {
                onTicketSelected(navigation.ticketId)
                viewModel.consumeNavigation()
            }
            TicketsNavigation.Login -> { onLoginRequired(); viewModel.consumeNavigation() }
            TicketsNavigation.RoleHome -> { onRoleHome(); viewModel.consumeNavigation() }
            null -> Unit
        }
    }
    MyTicketsContent(
        uiState = uiState,
        onBack = onBack,
        onTabSelected = viewModel::selectTab,
        onRetryUpcoming = viewModel::retryUpcoming,
        onRetryHistory = viewModel::retryHistory,
        onTogglePurchase = viewModel::togglePurchase,
        onTicketSelected = viewModel::onTicketSelected,
        onBackToCatalog = onBackToCatalog,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyTicketsContent(
    uiState: MyTicketsUiState,
    onBack: (() -> Unit)?,
    onTabSelected: (TicketsTab) -> Unit,
    onRetryUpcoming: () -> Unit,
    onRetryHistory: () -> Unit,
    onTogglePurchase: (String) -> Unit,
    onTicketSelected: (String) -> Unit,
    onBackToCatalog: () -> Unit,
) {
    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(R.string.tickets_title), onBack = onBack)
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = uiState.tab.ordinal, containerColor = MaterialTheme.colorScheme.background) {
                TicketsTab.entries.forEach { tab ->
                    Tab(
                        selected = uiState.tab == tab,
                        onClick = { onTabSelected(tab) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        text = { Text(stringResource(tab.labelRes())) },
                    )
                }
            }
            when (uiState.tab) {
                TicketsTab.UPCOMING -> UpcomingTab(
                    state = uiState.upcoming,
                    onRetry = onRetryUpcoming,
                    onTicketSelected = onTicketSelected,
                    onBackToCatalog = onBackToCatalog,
                )
                TicketsTab.HISTORY -> HistoryTab(
                    state = uiState.history,
                    expandedPurchaseId = uiState.expandedPurchaseId,
                    onRetry = onRetryHistory,
                    onTogglePurchase = onTogglePurchase,
                    onTicketSelected = onTicketSelected,
                )
            }
        }
    }
}

private fun TicketsTab.labelRes(): Int = when (this) {
    TicketsTab.UPCOMING -> R.string.tickets_tab_upcoming
    TicketsTab.HISTORY -> R.string.tickets_tab_history
}

@Composable
private fun UpcomingTab(
    state: TicketListState,
    onRetry: () -> Unit,
    onTicketSelected: (String) -> Unit,
    onBackToCatalog: () -> Unit,
) {
    when (state.status) {
        TicketListStatus.LOADING -> LoadingState(
            label = stringResource(R.string.tickets_loading),
            modifier = Modifier.testTag(TICKETS_LOADING_TAG),
        )
        TicketListStatus.CONTENT -> TicketList(state.tickets, onTicketSelected)
        TicketListStatus.EMPTY -> MessageState(
            icon = Icons.Outlined.ConfirmationNumber,
            title = stringResource(R.string.tickets_empty_upcoming),
            actionLabel = stringResource(R.string.tickets_back_to_catalog),
            onAction = onBackToCatalog,
            modifier = Modifier.testTag(TICKETS_MESSAGE_TAG),
        )
        TicketListStatus.OFFLINE -> Column(Modifier.fillMaxSize()) {
            OfflineNotice(onRetry)
            TicketList(state.tickets, onTicketSelected, Modifier.weight(1f))
        }
        TicketListStatus.ERROR -> MessageState(
            icon = Icons.Outlined.CloudOff,
            title = stringResource(state.error.messageRes()),
            actionLabel = stringResource(R.string.tickets_retry),
            onAction = onRetry,
            modifier = Modifier.testTag(TICKETS_MESSAGE_TAG),
        )
    }
}

@Composable
private fun HistoryTab(
    state: PurchaseListState?,
    expandedPurchaseId: String?,
    onRetry: () -> Unit,
    onTogglePurchase: (String) -> Unit,
    onTicketSelected: (String) -> Unit,
) {
    val current = state
    if (current == null) {
        LoadingState(
            label = stringResource(R.string.tickets_loading),
            modifier = Modifier.testTag(TICKETS_LOADING_TAG),
        )
        return
    }
    when (current.status) {
        PurchaseListStatus.LOADING -> LoadingState(
            label = stringResource(R.string.tickets_loading),
            modifier = Modifier.testTag(TICKETS_LOADING_TAG),
        )
        PurchaseListStatus.CONTENT -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(current.purchases, key = { it.id }) { purchase ->
                PurchaseCard(
                    purchase = purchase,
                    expanded = expandedPurchaseId == purchase.id,
                    onToggle = { onTogglePurchase(purchase.id) },
                    onTicketSelected = onTicketSelected,
                )
            }
        }
        PurchaseListStatus.EMPTY -> MessageState(
            icon = Icons.Outlined.ReceiptLong,
            title = stringResource(R.string.tickets_empty_history),
            modifier = Modifier.testTag(TICKETS_MESSAGE_TAG),
        )
        PurchaseListStatus.ERROR -> MessageState(
            icon = Icons.Outlined.CloudOff,
            title = stringResource(current.error.messageRes()),
            actionLabel = stringResource(R.string.tickets_retry),
            onAction = onRetry,
            modifier = Modifier.testTag(TICKETS_MESSAGE_TAG),
        )
    }
}

@Composable
private fun TicketList(
    tickets: List<Ticket>,
    onTicketSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(tickets, key = { it.id }) { ticket ->
            TicketCard(ticket, onClick = { onTicketSelected(ticket.id) })
        }
    }
}

@Composable
private fun TicketCard(ticket: Ticket, onClick: () -> Unit) {
    Card(
        Modifier
            .fillMaxWidth()
            .testTag(ticketCardTag(ticket.id))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PosterImage(
                url = ticket.posterUrl,
                title = ticket.movieTitle,
                contentDescription = stringResource(R.string.ticket_poster_description, ticket.movieTitle),
                showTitleOnFallback = false,
                modifier = Modifier.size(width = 72.dp, height = 108.dp).clip(MaterialTheme.shapes.medium),
            )
            Column(
                Modifier.padding(start = 14.dp).weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val isUsed = ticket.status == TicketStatus.USED
                Pill(
                    text = statusLabel(ticket.status),
                    contentColor = if (isUsed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.tertiary,
                    containerColor = if (isUsed) MaterialTheme.colorScheme.surfaceContainerHighest
                    else MaterialTheme.colorScheme.tertiaryContainer,
                )
                Text(
                    ticket.movieTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${ticket.cinemaName} · ${ticket.hallName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(formatSession(ticket.startsAt), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary)
                    Pill(
                        stringResource(R.string.ticket_seat, ticket.seat.row, ticket.seat.number),
                        contentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                }
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PurchaseCard(
    purchase: Purchase,
    expanded: Boolean,
    onToggle: () -> Unit,
    onTicketSelected: (String) -> Unit,
) {
    Card(
        Modifier.fillMaxWidth().testTag(purchaseCardTag(purchase.id)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                purchase.movieTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(purchase.cinemaName, style = MaterialTheme.typography.bodySmall)
            Text(formatPurchaseDate(purchase.purchasedAt), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTicketCount(purchase.tickets.size))
                Text(formatPrice(purchase.totalCents), style = MaterialTheme.typography.titleSmall)
            }
            if (expanded) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                purchase.tickets.forEach { ticket ->
                    TextButton(
                        onClick = { onTicketSelected(ticket.id) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(
                            "${formatSession(ticket.startsAt)} · ${ticket.seat.row}${ticket.seat.number}",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineNotice(onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.CloudOff, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(R.string.tickets_offline_notice),
            modifier = Modifier.weight(1f).padding(start = 8.dp),
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.tickets_retry))
        }
    }
}

internal fun TicketsUiError?.messageRes(): Int = when (this) {
    TicketsUiError.NETWORK -> R.string.error_network
    TicketsUiError.NOT_FOUND -> R.string.tickets_ticket_not_found
    TicketsUiError.UNEXPECTED, null -> R.string.error_unexpected
}
