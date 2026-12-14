package es.ulpgc.pamn.carteleracine.backend.admin

import es.ulpgc.pamn.carteleracine.backend.auth.EmailAlreadyRegisteredException
import es.ulpgc.pamn.carteleracine.backend.auth.PasswordResetRepository
import es.ulpgc.pamn.carteleracine.backend.auth.SessionTokens
import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.email.EmailMessage
import es.ulpgc.pamn.carteleracine.backend.email.EmailQueue
import es.ulpgc.pamn.carteleracine.backend.errors.NotFoundException
import es.ulpgc.pamn.carteleracine.backend.errors.parseUuid
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Gestión de las cuentas de trabajador desde el panel (HU-02, RF-16): las rutas solo reciben y responden. */
class WorkerService(
    private val database: Database,
    private val workers: WorkerRepository,
    private val resets: PasswordResetRepository,
    private val outgoingEmails: EmailQueue<EmailMessage>,
    private val passwordResetUrl: String,
    private val clock: Clock,
) {
    suspend fun list(): List<WorkerResponse> = database.dbQuery { workers.findAll() }.map(Worker::toResponse)

    suspend fun get(workerId: String): WorkerResponse {
        val id = idOf(workerId)
        return (database.dbQuery { workers.findById(id) } ?: throw NotFoundException()).toResponse()
    }

    /** Cuenta y código en una transacción; el correo de bienvenida sale después del commit (decisión 1). */
    suspend fun create(request: CreateWorkerRequest): WorkerResponse {
        val code = SessionTokens.generate()
        val worker = database.dbQuery {
            val now = clock.instant().truncatedTo(ChronoUnit.MILLIS)
            val created = workers.insertWorker(request.trimmedName, request.normalizedEmail, now)
                ?: throw EmailAlreadyRegisteredException()
            resets.insertCode(created.id, SessionTokens.fingerprintOf(code), now)
            created
        }
        sendWelcome(worker, code)
        return worker.toResponse()
    }

    /**
     * Orden de bloqueo: códigos → users (plan, sección 3). Si cambia el correo, los códigos sin usar se borran: el
     * enlace iba a la dirección equivocada (decisión 3). Si además aún no tiene contraseña y queda activo, recibe un
     * correo de bienvenida nuevo en la dirección corregida (decisión 7).
     */
    suspend fun update(workerId: String, request: UpdateWorkerRequest): WorkerResponse {
        val id = idOf(workerId)
        val (worker, welcomeCode) = database.dbQuery {
            val current = workers.findById(id) ?: throw NotFoundException()
            val newEmail = request.normalizedEmail?.takeIf { it != current.email }   // el mismo correo no cuenta
            if (newEmail != null) {
                if (workers.isEmailTakenByOther(newEmail, id)) throw EmailAlreadyRegisteredException()
                resets.deleteUnusedCodes(id)
            }
            // Después de los códigos, como en la baja; contraseña y estado se deciden con la fila ya bloqueada
            val locked = workers.lockById(id) ?: throw NotFoundException()
            val now = clock.instant().truncatedTo(ChronoUnit.MILLIS)
            val reactivate = request.isActive == true
            workers.update(id, request.trimmedName, newEmail, reactivate, now)
            val updated = locked.copy(
                name = request.trimmedName ?: locked.name, email = newEmail ?: locked.email,
                isActive = locked.isActive || reactivate,
            )
            val isWelcomeNeeded = newEmail != null && !updated.hasPassword && updated.isActive
            val code = if (isWelcomeNeeded) SessionTokens.generate() else null
            code?.let { resets.insertCode(id, SessionTokens.fingerprintOf(it), now) }
            updated to code
        }
        welcomeCode?.let { sendWelcome(worker, it) }
        return worker.toResponse()
    }

    /**
     * Baja (RF-16): una transacción con el orden códigos → users → sessions, el mismo que el cambio de contraseña,
     * para que las dos no se bloqueen en ciclo (escenario 11). Sus enlaces pendientes dejan de servir (decisión 4).
     */
    suspend fun deactivate(workerId: String) {
        val id = idOf(workerId)
        database.dbQuery {
            resets.deleteUnusedCodes(id)   // si el id no es de un trabajador, la excepción lo deshace
            if (!workers.deactivate(id, clock.instant().truncatedTo(ChronoUnit.MILLIS))) throw NotFoundException()
            resets.closeAllSessions(id)
        }
    }

    private fun sendWelcome(worker: Worker, code: String) =
        outgoingEmails.offer(WorkerWelcomeEmail.compose(worker.email, worker.name, passwordResetUrl, code))

    /** Un id que no es UUID es como uno que no existe: 404. */
    private fun idOf(workerId: String): UUID = parseUuid(workerId) ?: throw NotFoundException()
}
