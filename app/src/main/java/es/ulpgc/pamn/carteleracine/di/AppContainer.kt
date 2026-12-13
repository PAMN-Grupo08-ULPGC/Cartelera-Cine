package es.ulpgc.pamn.carteleracine.di

import android.content.Context
import es.ulpgc.pamn.carteleracine.BuildConfig
import es.ulpgc.pamn.carteleracine.data.auth.AuthRepository
import es.ulpgc.pamn.carteleracine.data.booking.BookingRepository
import es.ulpgc.pamn.carteleracine.data.booking.CheckoutStore
import es.ulpgc.pamn.carteleracine.data.catalog.AndroidLocationProvider
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.catalog.JsonCatalogCache
import es.ulpgc.pamn.carteleracine.data.detail.MovieDetailRepository
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyRepository
import es.ulpgc.pamn.carteleracine.data.remote.ApiJson
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.AuthInterceptor
import es.ulpgc.pamn.carteleracine.data.reminders.AlarmReminderScheduler
import es.ulpgc.pamn.carteleracine.data.reminders.ReminderPlanner
import es.ulpgc.pamn.carteleracine.data.reminders.ReminderScheduler
import es.ulpgc.pamn.carteleracine.data.session.InMemorySessionStore
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import es.ulpgc.pamn.carteleracine.data.tickets.JsonTicketCache
import es.ulpgc.pamn.carteleracine.data.tickets.TicketRepository
import es.ulpgc.pamn.carteleracine.data.validation.TicketValidationRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File

/**
 * Inyección de dependencias a mano (como en el backend, ADR-020): se crea una
 * sola vez en [es.ulpgc.pamn.carteleracine.CarteleraApplication] y los
 * ViewModel reciben de aquí lo que necesitan por constructor.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val reminderScheduler: ReminderScheduler = AlarmReminderScheduler(appContext)
    val reminderPlanner = ReminderPlanner(reminderScheduler)

    /** Al vaciarse la sesión (cerrar sesión o caducar el token) se cancelan los avisos. */
    val sessionStore: SessionStore = InMemorySessionStore(
        onSessionCleared = { reminderScheduler.cancelAll() },
    )

    private val httpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(sessionStore))
        .build()

    val apiService: ApiService = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(httpClient)
        .addConverterFactory(ApiJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ApiService::class.java)

    val authRepository = AuthRepository(apiService, sessionStore)
    val bookingRepository = BookingRepository(apiService, sessionStore)
    val checkoutStore = CheckoutStore()

    val catalogRepository = CatalogRepository(
        apiService,
        JsonCatalogCache(File(appContext.filesDir, "catalog.json")),
        AndroidLocationProvider(appContext),
    )

    val movieDetailRepository = MovieDetailRepository(apiService, catalogRepository)

    val occupancyRepository = OccupancyRepository(apiService, catalogRepository)

    val ticketRepository = TicketRepository(
        apiService,
        JsonTicketCache(File(appContext.filesDir, "tickets.json")),
        reminderPlanner,
    )

    val ticketValidationRepository = TicketValidationRepository(apiService)
}
