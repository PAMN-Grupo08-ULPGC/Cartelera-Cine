package es.ulpgc.pamn.carteleracine.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Recibe el aviso programado y publica la notificación (RF-12). */
class SessionReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ticketId = intent.getStringExtra(EXTRA_TICKET_ID) ?: return
        val movieTitle = intent.getStringExtra(EXTRA_MOVIE_TITLE) ?: return
        SessionReminderNotifications.show(context, ticketId, movieTitle)
    }

    companion object {
        const val ACTION = "es.ulpgc.pamn.carteleracine.action.SESSION_REMINDER"
        const val EXTRA_TICKET_ID = "ticketId"
        const val EXTRA_MOVIE_TITLE = "movieTitle"

        fun intent(context: Context, ticketId: String?, movieTitle: String?): Intent =
            Intent(context, SessionReminderReceiver::class.java)
                .setAction(ACTION)
                .putExtra(EXTRA_TICKET_ID, ticketId)
                .putExtra(EXTRA_MOVIE_TITLE, movieTitle)
    }
}
