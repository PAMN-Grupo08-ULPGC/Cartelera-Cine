package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import java.time.Instant

enum class OccupancyStatus { LOADING, CONTENT, NOT_FOUND, ERROR }

/** Navegación de un solo uso que pide el ViewModel. */
sealed interface OccupancyNavigation {
    data object Login : OccupancyNavigation
    data object RoleHome : OccupancyNavigation
}

/** Cifras del contrato con «faltan por llegar» ya calculado. */
data class OccupancyFigures(val capacity: Int, val soldCount: Int, val validatedCount: Int) {
    val remaining: Int get() = (soldCount - validatedCount).coerceAtLeast(0)
}

data class OccupancyUiState(
    val context: OccupancyContext? = null,
    val status: OccupancyStatus = OccupancyStatus.LOADING,
    val figures: OccupancyFigures? = null,
    val lastUpdatedAt: Instant? = null,
    val isRefreshing: Boolean = false,
    val refreshWarning: Boolean = false,
    val error: OccupancyError? = null,
    val navigation: OccupancyNavigation? = null,
)
