package es.ulpgc.pamn.carteleracine.backend

import es.ulpgc.pamn.carteleracine.backend.admin.WorkerRepository
import es.ulpgc.pamn.carteleracine.backend.admin.WorkerService
import es.ulpgc.pamn.carteleracine.backend.admin.workerRoutes
import es.ulpgc.pamn.carteleracine.backend.auth.AuthService
import es.ulpgc.pamn.carteleracine.backend.auth.PasswordResetRepository
import es.ulpgc.pamn.carteleracine.backend.auth.PasswordResetService
import es.ulpgc.pamn.carteleracine.backend.auth.passwordResetRoutes
import es.ulpgc.pamn.carteleracine.backend.auth.SessionRepository
import es.ulpgc.pamn.carteleracine.backend.auth.UserRepository
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingRepository
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingService
import es.ulpgc.pamn.carteleracine.backend.bookings.RELEASE_INTERVAL
import es.ulpgc.pamn.carteleracine.backend.bookings.bookingRoutes
import es.ulpgc.pamn.carteleracine.backend.bookings.launchExpiredBookingsJob
import es.ulpgc.pamn.carteleracine.backend.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.backend.catalog.CatalogService
import es.ulpgc.pamn.carteleracine.backend.catalog.catalogRoutes
import es.ulpgc.pamn.carteleracine.backend.auth.authRoutes
import es.ulpgc.pamn.carteleracine.backend.auth.configureAuthentication
import es.ulpgc.pamn.carteleracine.backend.auth.createInitialAdminIfMissing
import es.ulpgc.pamn.carteleracine.backend.config.toAppConfig
import es.ulpgc.pamn.carteleracine.backend.database.connectDatabase
import es.ulpgc.pamn.carteleracine.backend.email.EmailMessage
import es.ulpgc.pamn.carteleracine.backend.email.EmailQueue
import es.ulpgc.pamn.carteleracine.backend.email.EmailSender
import es.ulpgc.pamn.carteleracine.backend.email.LogEmailSender
import es.ulpgc.pamn.carteleracine.backend.email.SmtpEmailSender
import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.errors.configureErrorHandling
import es.ulpgc.pamn.carteleracine.backend.health.healthRoutes
import es.ulpgc.pamn.carteleracine.backend.occupancy.OccupancyRepository
import es.ulpgc.pamn.carteleracine.backend.occupancy.OccupancyService
import es.ulpgc.pamn.carteleracine.backend.occupancy.occupancyRoutes
import es.ulpgc.pamn.carteleracine.backend.tickets.QrCodeSigner
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketRepository
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketService
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketValidationRepository
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketValidationService
import es.ulpgc.pamn.carteleracine.backend.tickets.ticketRoutes
import es.ulpgc.pamn.carteleracine.backend.tickets.ticketValidationRoutes
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.calllogging.processingTimeMillis
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.slf4j.event.Level
import java.time.Clock

const val API_PREFIX = "/api/v1"

private val requestLogger = LoggerFactory.getLogger("Requests")

/** Punto de entrada que llama EngineMain según application.yaml. */
fun Application.module() = configureApplication(Clock.systemUTC())

/**
 * Monta el servidor en orden: configuración → base de datos → plugins → rutas (ADR-020).
 * [emailSender] solo lo pasan los tests; si no, sale de la configuración (spec 005, decisión 4).
 */
fun Application.configureApplication(clock: Clock, emailSender: EmailSender? = null) {
    val config = environment.config.toAppConfig()
    val database = connectDatabase(config.database, config.isSeedDataEnabled)
    createInitialAdminIfMissing(database, config.initialAdmin)   // después de Flyway: la tabla ya existe

    configureRequestLogging()
    configureErrorHandling()             // antes que las rutas: así cubre todos los errores
    val sessions = SessionRepository(database, clock)
    val users = UserRepository(database)
    val auth = AuthService(database, users, sessions)
    val qrSigner = QrCodeSigner(config.qrSecret)
    val bookings = BookingService(database, BookingRepository(), clock, qrSigner)
    val catalog = CatalogService(CatalogRepository(database, clock), clock)
    val tickets = TicketService(TicketRepository(database), qrSigner, clock)
    val ticketValidation =
        TicketValidationService(TicketValidationRepository(database), qrSigner, clock)
    val occupancy = OccupancyService(OccupancyRepository(database), clock)
    val expiredBookingsJob = launchExpiredBookingsJob(RELEASE_INTERVAL) { bookings.releaseExpired() }   // RF-11
    val sender = emailSender ?: config.email?.let(::SmtpEmailSender) ?: LogEmailSender
    val resetCodes = PasswordResetRepository()   // la comparten la recuperación y el alta de trabajadores
    val passwordResets = PasswordResetService(database, resetCodes, sender, config.passwordResetUrl, clock)
    val resetRequests = EmailQueue<String>(this) { passwordResets.sendResetEmail(it) }   // RF-15
    val outgoingEmails = EmailQueue<EmailMessage>(this) { sender.send(it) }              // correos ya compuestos (RF-16)
    val workers = WorkerService(
        database, WorkerRepository(), resetCodes, outgoingEmails, config.passwordResetUrl, clock,
    )
    // Al parar, se espera a que acaben la pasada de limpieza y el correo en curso antes de cerrar el pool. Lo que
    // quede en la cola se pierde: es aceptable, porque quien no reciba el correo puede volver a pedirlo
    monitor.subscribe(ApplicationStopping) {
        runBlocking {
            expiredBookingsJob.cancelAndJoin()
            resetRequests.job.cancelAndJoin()
            outgoingEmails.job.cancelAndJoin()
        }
    }
    configureAuthentication(sessions)
    install(ContentNegotiation) {
        json(AppJson)                    // el mismo JSON estricto en toda la API
    }
    routing {
        route(API_PREFIX) {
            healthRoutes(database)
            catalogRoutes(catalog)
            ticketRoutes(tickets)
            ticketValidationRoutes(ticketValidation)
            occupancyRoutes(occupancy)
            authRoutes(auth)
            passwordResetRoutes(resetRequests, passwordResets)
            workerRoutes(workers)
            bookingRoutes(bookings)
        }
    }
}

/** Una línea por petición: `GET /api/v1/health -> 200 (3 ms)` (INF-12). */
private fun Application.configureRequestLogging() {
    install(CallLogging) {
        level = Level.INFO
        logger = requestLogger
        disableDefaultColors()
        // Solo método, ruta sin query, estado y duración: nunca cabeceras ni cuerpo, así no sale el token
        format { call ->
            val status = call.response.status()?.value ?: "?"
            "${call.request.httpMethod.value} ${call.request.path()} -> $status (${call.processingTimeMillis()} ms)"
        }
    }
}
