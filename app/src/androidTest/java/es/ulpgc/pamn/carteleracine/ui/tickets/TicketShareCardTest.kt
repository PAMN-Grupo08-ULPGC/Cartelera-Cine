package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TicketShareCardTest {
    @get:Rule val composeRule = createComposeRule()

    private val ticket = Ticket(
        id = "t1",
        movieTitle = "Dune",
        posterUrl = "",
        cinemaName = "Cine 1",
        hallName = "Sala 3",
        startsAt = "2026-12-13T20:30:00Z",
        seat = SeatLabel("s1", "F", 12),
        qrCode = "v1.t1.firma",
        status = TicketStatus.VALID,
    )

    @Test fun muestraLosDatosYElQr() {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) { TicketShareCard(ticket) }
        }
        composeRule.onNodeWithText("Dune").assertIsDisplayed()
        composeRule.onNodeWithText("Cine 1 · Sala 3").assertIsDisplayed()
        composeRule.onNodeWithText("Fila F · Asiento 12").assertIsDisplayed()
        composeRule.onNodeWithTag(TICKET_SHARE_QR_TAG).assertIsDisplayed()
    }
}
