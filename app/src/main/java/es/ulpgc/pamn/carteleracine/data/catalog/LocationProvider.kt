package es.ulpgc.pamn.carteleracine.data.catalog

import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema

/** T3.4 lo implementa con el LocationManager del sistema. */
interface LocationProvider {
    /** Cine más cercano a la posición actual, o `null` si no hay ubicación. */
    suspend fun nearestCinema(cinemas: List<Cinema>): Cinema?
}
