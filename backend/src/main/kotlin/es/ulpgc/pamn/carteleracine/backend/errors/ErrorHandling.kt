package es.ulpgc.pamn.carteleracine.backend.errors

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes.INTERNAL_ERROR
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes.METHOD_NOT_ALLOWED
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes.NOT_FOUND
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes.UNAUTHENTICATED
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes.VALIDATION_FAILED
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.AuthScheme
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.requestvalidation.RequestValidation
import io.ktor.server.plugins.requestvalidation.RequestValidationException
import io.ktor.server.plugins.requestvalidation.ValidationResult
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.MissingFieldException
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("ErrorHandling")
private val ProblemJsonType = ContentType("application", "problem+json")
private val UNKNOWN_KEY = Regex("unknown key '([^']+)'")
private const val FIELD_SEPARATOR = ": "   // los motivos de RequestValidation van como "campo: mensaje"

/** JSON de la API: estricto (sin modo permisivo, campos desconocidos = error) y sin enviar nulos. */
val AppJson = Json { explicitNulls = false }

suspend fun ApplicationCall.respondProblem(problem: ProblemDetail) = respondText(
    AppJson.encodeToString(ProblemDetail.serializer(), problem), ProblemJsonType, HttpStatusCode.fromValue(problem.status),
)

private fun ApplicationCall.problem(type: String, title: String, status: HttpStatusCode, errors: List<FieldError>? = null) =
    ProblemDetail(type = type, title = title, status = status.value, instance = request.path(), errors = errors)

/** Traduce cualquier error a application/problem+json (INF-05). */
fun Application.configureErrorHandling() {
    install(RequestValidation) {
        validate<Validatable> { body ->   // se aplica a todo DTO que implemente Validatable
            val errors = body.validate()
            if (errors.isEmpty()) ValidationResult.Valid
            else ValidationResult.Invalid(errors.map { "${it.field}$FIELD_SEPARATOR${it.message}" })
        }
    }
    install(StatusPages) {
        exception<ApiException> { call, cause -> call.respondProblem(cause.toProblemDetail(call.request.path())) }
        exception<RequestValidationException> { call, cause ->   // límites de los DTO
            val errors = cause.reasons.map {
                FieldError(it.substringBefore(FIELD_SEPARATOR), it.substringAfter(FIELD_SEPARATOR))
            }
            call.respondProblem(call.problem(VALIDATION_FAILED, "Invalid request body", HttpStatusCode.BadRequest, errors))
        }
        exception<BadRequestException> { call, cause ->   // JSON mal formado, campo que falta o que sobra
            call.respondProblem(
                call.problem(VALIDATION_FAILED, "Invalid request body", HttpStatusCode.BadRequest, fieldErrorsOf(cause)),
            )
        }
        exception<Throwable> { call, cause ->
            logger.error("Error no previsto en ${call.request.httpMethod.value} ${call.request.path()}", cause)
            call.respondProblem(call.problem(INTERNAL_ERROR, "Internal server error", HttpStatusCode.InternalServerError))
        }
        status(HttpStatusCode.Unauthorized) { call, _ ->   // el desafío del proveedor Bearer llega vacío
            call.response.header(HttpHeaders.WWWAuthenticate, AuthScheme.Bearer)
            call.respondProblem(call.problem(UNAUTHENTICATED, "Authentication required", HttpStatusCode.Unauthorized))
        }
        status(HttpStatusCode.NotFound) { call, _ ->
            call.respondProblem(call.problem(NOT_FOUND, "Resource not found", HttpStatusCode.NotFound))
        }
        status(HttpStatusCode.MethodNotAllowed) { call, _ ->
            call.respondProblem(call.problem(METHOD_NOT_ALLOWED, "Method not allowed", HttpStatusCode.MethodNotAllowed))
        }
    }
}

/** Busca en la cadena de causas qué campo provocó el error de deserialización, si se puede saber. */
@OptIn(ExperimentalSerializationApi::class)
private fun fieldErrorsOf(cause: Throwable): List<FieldError>? {
    val causes = generateSequence(cause) { it.cause }.toList()
    causes.filterIsInstance<MissingFieldException>().firstOrNull()?.let { missing ->
        return missing.missingFields.map { FieldError(it, "Required field is missing") }
    }
    val unknownKey = causes.firstNotNullOfOrNull { it.message?.let(UNKNOWN_KEY::find) }
    return unknownKey?.let { listOf(FieldError(it.groupValues[1], "Field is not part of the contract")) }
}
