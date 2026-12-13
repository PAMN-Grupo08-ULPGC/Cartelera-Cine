package es.ulpgc.pamn.carteleracine.data.reminders

import java.time.Instant

/** Programa y cancela los avisos de sesión; se aísla del sistema para poder probarlo. */
interface ReminderScheduler {
    fun schedule(ticketId: String, sessionKey: String, movieTitle: String, at: Instant)
    fun cancelAll()
}
