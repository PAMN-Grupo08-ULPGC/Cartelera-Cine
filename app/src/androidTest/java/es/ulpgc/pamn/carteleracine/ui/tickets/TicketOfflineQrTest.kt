package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import es.ulpgc.pamn.carteleracine.data.tickets.CachedTickets
import es.ulpgc.pamn.carteleracine.data.tickets.JsonTicketCache
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * CP-07: una entrada consultada antes se muestra sin conexión con su QR.
 * Se comprueba la caché en disco (sin red) y el dibujo del QR.
 */
@RunWith(AndroidJUnit4::class)
class TicketOfflineQrTest {
    @get:Rule val composeRule = createComposeRule()

    private val ticket = Ticket(
        id = "t1",
        movieTitle = "Dune",
        posterUrl = "",
        cinemaName = "Cine Las Arenas",
        hallName = "Sala 3",
        startsAt = "2026-12-10T20:30:00Z",
        seat = SeatLabel("seat-t1", "F", 12),
        qrCode = "v1.t1.firma",
        status = TicketStatus.VALID,
    )

    @Test fun showsCachedTicketQrOffline() {
        runBlocking {
            val cache = JsonTicketCache(File.createTempFile("tickets", ".json"))
            cache.save(CachedTickets(upcoming = listOf(ticket)))
            val cached = cache.load()!!.upcoming.single()

            composeRule.setContent {
                CarteleraCineTheme(dynamicColor = false) {
                    TicketDetailContent(
                        uiState = TicketDetailUiState(
                            status = TicketDetailStatus.CONTENT,
                            ticket = cached,
                            fromCache = true,
                        ),
                        onBack = {},
                        onRetry = {},
                        onReminderChange = {},
                        onOpenSettings = {},
                        onShare = {},
                        onShareDismiss = {},
                    )
                }
            }

            composeRule.onNodeWithText("Dune").assertIsDisplayed()
            composeRule.onNodeWithTag(TICKET_DETAIL_QR_TAG).assertIsDisplayed()
            composeRule.onNodeWithContentDescription("Código QR de la entrada")
                .assertIsDisplayed()
        }
    }
}
