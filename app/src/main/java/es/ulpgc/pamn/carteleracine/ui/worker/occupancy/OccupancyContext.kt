package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import androidx.lifecycle.SavedStateHandle

/** Datos de la sesión que `Occupancy` no devuelve y se reutilizan de la pantalla anterior. */
data class OccupancyContext(
    val movieTitle: String,
    val cinemaName: String,
    val hallName: String,
    val startsAt: String,
)

private const val MOVIE_TITLE = "occupancy.movieTitle"
private const val CINEMA_NAME = "occupancy.cinemaName"
private const val HALL_NAME = "occupancy.hallName"
private const val STARTS_AT = "occupancy.startsAt"

fun SavedStateHandle.saveOccupancyContext(context: OccupancyContext) {
    set(MOVIE_TITLE, context.movieTitle)
    set(CINEMA_NAME, context.cinemaName)
    set(HALL_NAME, context.hallName)
    set(STARTS_AT, context.startsAt)
}

fun SavedStateHandle.readOccupancyContext(): OccupancyContext? {
    val movieTitle = get<String>(MOVIE_TITLE) ?: return null
    val cinemaName = get<String>(CINEMA_NAME) ?: return null
    val hallName = get<String>(HALL_NAME) ?: return null
    val startsAt = get<String>(STARTS_AT) ?: return null
    return OccupancyContext(movieTitle, cinemaName, hallName, startsAt)
}
