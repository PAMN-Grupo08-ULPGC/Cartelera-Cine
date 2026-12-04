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
        val id = parseUuid(workerId) ?: throw NotFoundException()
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

    private fun sendWelcome(worker: Worker, code: String) =
        outgoingEmails.offer(WorkerWelcomeEmail.compose(worker.email, worker.name, passwordResetUrl, code))

    private fun idOf(workerId: String): UUID = parseUuid(workerId) ?: throw NotFoundException()
}
