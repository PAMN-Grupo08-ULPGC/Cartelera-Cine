package es.ulpgc.pamn.carteleracine.data.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import es.ulpgc.pamn.carteleracine.notifications.SessionReminderReceiver
import java.time.Instant

/** Programa avisos exactos con AlarmManager; si no hay permiso, usa una alarma inexacta. */
class AlarmReminderScheduler(private val context: Context) : ReminderScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override fun schedule(ticketId: String, sessionKey: String, movieTitle: String, at: Instant) {
        if (alarmManager == null) return
        // Sin permiso no se programa nada (RF-12); si se revoca después, `show` tampoco publica.
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val pending = pendingIntent(sessionKey, ticketId, movieTitle)
        val triggerAt = at.toEpochMilli()
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        runCatching {
            if (exact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        }
        preferences.edit()
            .putStringSet(
                KEY_SCHEDULED,
                preferences.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty() + sessionKey,
            )
            .apply()
    }

    override fun cancelAll() {
        preferences.getStringSet(KEY_SCHEDULED, emptySet()).orEmpty().forEach { sessionKey ->
            alarmManager?.cancel(pendingIntent(sessionKey, null, null))
        }
        preferences.edit().remove(KEY_SCHEDULED).apply()
    }

    private fun pendingIntent(
        sessionKey: String,
        ticketId: String?,
        movieTitle: String?,
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        sessionKey.hashCode(),
        SessionReminderReceiver.intent(context, ticketId, movieTitle),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val PREFERENCES = "session_reminders"
        const val KEY_SCHEDULED = "scheduled"
    }
}
