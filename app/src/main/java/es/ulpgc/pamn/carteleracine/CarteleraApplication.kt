package es.ulpgc.pamn.carteleracine

import android.app.Application
import es.ulpgc.pamn.carteleracine.di.AppContainer
import es.ulpgc.pamn.carteleracine.notifications.SessionReminderNotifications

/** Punto de entrada del proceso: crea el contenedor de dependencias una sola vez. */
class CarteleraApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        SessionReminderNotifications.createChannel(this)
    }
}
