package es.ulpgc.pamn.carteleracine.data.remote.dto

import kotlinx.serialization.Serializable

/** Error RFC 7807 del contrato. Los campos que no se usan aquí (instance, firstUsedAt…) se ignoran. */
@Serializable
data class ProblemDetail(
    val type: String,
    val title: String,
    val status: Int,
    val detail: String? = null,
    val errors: List<FieldError>? = null,
)

@Serializable
data class FieldError(val field: String, val message: String)
