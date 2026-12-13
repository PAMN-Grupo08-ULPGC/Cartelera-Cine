package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
class TicketDetailScreenTest {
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

    private fun show(
        uiState: TicketDetailUiState,
        onReminderChange: (Boolean) -> Unit = {},
        onOpenSettings: () -> Unit = {},
    ) {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                TicketDetailContent(
                    uiState = uiState,
                    onBack = {},
                    onRetry = {},
                    onReminderChange = onReminderChange,
                    onOpenSettings = onOpenSettings,
                )
            }
        }
    }

    private fun content(
        canRemind: Boolean = true,
        reminderEnabled: Boolean = true,
        notificationsAllowed: Boolean = true,
    ) = TicketDetailUiState(
        status = TicketDetailStatus.CONTENT,
        ticket = ticket,
        canRemind = canRemind,
        reminderEnabled = reminderEnabled,
        notificationsAllowed = notificationsAllowed,
    )

    @Test fun elAvisoSePuedeDesactivar() {
        var value: Boolean? = null
        show(content(), onReminderChange = { value = it })
        composeRule.onNodeWithTag(TICKET_REMINDER_SWITCH_TAG, useUnmergedTree = true).performClick()
        assertEquals(false, value)
    }

    @Test fun elAvisoSeDeshabilitaSiLaSesionEmpezo() {
        show(content(canRemind = false))
        composeRule.onNodeWithTag(TICKET_REMINDER_SWITCH_TAG, useUnmergedTree = true)
            .assertIsNotEnabled()
        composeRule.onNodeWithText("La sesión ya ha empezado", substring = true)
            .assertIsDisplayed()
    }

    @Test fun sinPermisoSeInformaYSePuedeAbrirAjustes() {
        var opened = 0
        show(content(notificationsAllowed = false), onOpenSettings = { opened++ })
        composeRule.onNodeWithText("No recibirás avisos", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Abrir ajustes").performClick()
        assertEquals(1, opened)
    }
}
