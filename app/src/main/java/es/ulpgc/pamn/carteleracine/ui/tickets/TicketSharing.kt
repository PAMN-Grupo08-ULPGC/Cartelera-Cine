package es.ulpgc.pamn.carteleracine.ui.tickets

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import es.ulpgc.pamn.carteleracine.R
import java.io.File

/** Intención para enviar la imagen de una entrada a otra aplicación (RF-17). */
fun shareTicketIntent(context: Context, file: File): Intent {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, context.getString(R.string.ticket_share_chooser))
}
