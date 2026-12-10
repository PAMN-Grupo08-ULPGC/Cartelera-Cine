package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MyTicketsScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private fun ticket(id: String = "t1", status: TicketStatus = TicketStatus.VALID) = Ticket(
        id = id,
        movieTitle = "Dune",
        posterUrl = "",
        cinemaName = "Cine Las Arenas",
        hallName = "Sala 3",
        startsAt = "2026-12-10T20:30:00Z",
        seat = SeatLabel("seat-$id", "F", 12),
        qrCode = "v1.$id.firma",
        status = status,
    )

    private fun state(
        tab: TicketsTab = TicketsTab.UPCOMING,
        upcoming: TicketListState = TicketListState(
            status = TicketListStatus.CONTENT,
            tickets = listOf(ticket()),
        ),
        history: PurchaseListState? = null,
    ) = MyTicketsUiState(tab = tab, upcoming = upcoming, history = history)

    private fun show(
        uiState: MyTicketsUiState,
        onTabSelected: (TicketsTab) -> Unit = {},
        onRetryUpcoming: () -> Unit = {},
        onRetryHistory: () -> Unit = {},
        onTicketSelected: (String) -> Unit = {},
        onBackToCatalog: () -> Unit = {},
    ) {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                MyTicketsContent(
                    uiState = uiState,
                    onBack = {},
                    onTabSelected = onTabSelected,
                    onRetryUpcoming = onRetryUpcoming,
                    onRetryHistory = onRetryHistory,
                    onTogglePurchase = {},
                    onTicketSelected = onTicketSelected,
                    onBackToCatalog = onBackToCatalog,
                )
            }
        }
    }

    @Test fun muestraLasProximasEntradas() {
        show(state())
        composeRule.onNodeWithTag(ticketCardTag("t1")).assertIsDisplayed()
        composeRule.onNodeWithText("Dune").assertIsDisplayed()
    }

    @Test fun marcaLaEntradaUsada() {
        show(state(upcoming = TicketListState(
            status = TicketListStatus.CONTENT,
            tickets = listOf(ticket(status = TicketStatus.USED)),
        )))
        composeRule.onNodeWithText("Usada").assertIsDisplayed()
    }

    @Test fun muestraElVacioDeProximas() {
        show(state(upcoming = TicketListState(status = TicketListStatus.EMPTY)))
        composeRule.onNodeWithText("No tienes entradas próximas.").assertIsDisplayed()
    }

    @Test fun muestraElVacioDelHistorial() {
        show(state(
            tab = TicketsTab.HISTORY,
            history = PurchaseListState(status = PurchaseListStatus.EMPTY),
        ))
        composeRule.onNodeWithText("Aún no has hecho ninguna compra.").assertIsDisplayed()
    }

    @Test fun reintentaTrasUnError() {
        var retries = 0
        show(
            state(upcoming = TicketListState(
                status = TicketListStatus.ERROR,
                error = TicketsUiError.NETWORK,
            )),
            onRetryUpcoming = { retries++ },
        )
        composeRule.onNodeWithText("Reintentar").performClick()
        assertEquals(1, retries)
    }

    @Test fun abreElDetalleDeUnaEntrada() {
        var selected: String? = null
        show(state(), onTicketSelected = { selected = it })
        composeRule.onNodeWithTag(ticketCardTag("t1")).performClick()
        assertEquals("t1", selected)
    }

    @Test fun cambiaDePestana() {
        var tab: TicketsTab? = null
        show(state(), onTabSelected = { tab = it })
        composeRule.onNodeWithText("Historial").performClick()
        assertEquals(TicketsTab.HISTORY, tab)
    }
}
