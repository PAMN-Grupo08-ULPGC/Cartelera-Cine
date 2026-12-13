package es.ulpgc.pamn.carteleracine.ui.tickets

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TicketShareCaptureTest {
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

    @Test fun laCapturaDibujaElQr() {
        var image: ImageBitmap? = null
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                TicketShareCapture(ticket, request = true, onImage = { image = it })
            }
        }
        composeRule.waitUntil(5_000) { image != null }
        // La capa gráfica produce un bitmap HARDWARE: se copia para poder leer píxeles
        val bitmap = image!!.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
        var dark = false
        for (x in 0 until bitmap.width step 7) {
            for (y in 0 until bitmap.height step 7) {
                if (bitmap.getPixel(x, y) == Color.BLACK) dark = true
            }
        }
        assertTrue(dark)
    }

    @Test fun escribeYBorraElPng() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val share = TicketShareImage(context)
        share.delete("t1")
        val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888).asImageBitmap()
        val file = share.write(bitmap, "t1")
        assertTrue(file.exists())
        assertTrue(file.length() > 0)
        share.delete("t1")
        assertFalse(file.exists())
    }
}
