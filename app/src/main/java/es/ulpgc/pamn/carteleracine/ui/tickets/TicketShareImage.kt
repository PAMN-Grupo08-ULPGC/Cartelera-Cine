package es.ulpgc.pamn.carteleracine.ui.tickets

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Guarda y borra el PNG que se comparte de una entrada (spec app 008). */
class TicketShareImage(private val context: Context) {
    fun file(ticketId: String): File =
        File(File(context.cacheDir, DIRECTORY), "ticket-$ticketId.png")

    suspend fun write(bitmap: ImageBitmap, ticketId: String): File = withContext(Dispatchers.IO) {
        val file = file(ticketId)
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file
    }

    fun delete(ticketId: String) {
        file(ticketId).delete()
    }

    companion object {
        /** Debe coincidir con `res/xml/file_paths.xml`. */
        const val DIRECTORY = "shared_tickets"
    }
}
