package es.ulpgc.pamn.carteleracine.support

import es.ulpgc.pamn.carteleracine.data.catalog.LocationProvider
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema

class FakeLocationProvider(var nearest: Cinema? = null) : LocationProvider {
    var calls = 0
    override suspend fun nearestCinema(cinemas: List<Cinema>): Cinema? {
        calls++
        return nearest
    }
}
