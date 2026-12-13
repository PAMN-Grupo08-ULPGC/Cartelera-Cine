package es.ulpgc.pamn.carteleracine.ui.tickets

import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TicketSharingTest {
    @Test fun laIntencionAdjuntaLaImagen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = TicketShareImage(context).file("t1").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val chooser = shareTicketIntent(context, file)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.extras?.get(Intent.EXTRA_INTENT) as Intent
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/png", send.type)
        assertNotNull(send.extras?.get(Intent.EXTRA_STREAM) as? Uri)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        file.delete()
        Unit
    }
}
