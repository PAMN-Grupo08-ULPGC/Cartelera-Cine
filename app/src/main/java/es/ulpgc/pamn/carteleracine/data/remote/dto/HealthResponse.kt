package es.ulpgc.pamn.carteleracine.data.remote.dto

import kotlinx.serialization.Serializable

/** `HealthResponse` de `docs/spec/openapi.yaml`. */
@Serializable
data class HealthResponse(val status: String)
