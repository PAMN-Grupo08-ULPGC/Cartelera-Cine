package es.ulpgc.pamn.carteleracine.ui.navigation

import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationReturnTest {
    @Test
    fun customerResumesMovieDetailAfterAuthentication() {
        val requestedRoute = AppRoute.movieDetail("movie-123")

        assertEquals(
            requestedRoute,
            destinationAfterAuthentication(requestedRoute, Role.CUSTOMER),
        )
    }

    @Test
    fun customerReturnsToCatalogForOtherRestrictedDestinations() {
        assertEquals(
            AppRoute.CATALOG,
            destinationAfterAuthentication(AppRoute.UPCOMING_TICKETS, Role.CUSTOMER),
        )
    }

    @Test
    fun workerReturnsToScannerInsteadOfRequestedDestination() {
        assertEquals(
            AppRoute.WORKER_SCAN,
            destinationAfterAuthentication(AppRoute.occupancy("showtime-123"), Role.WORKER),
        )
    }

    @Test
    fun missingRequestedDestinationUsesRoleStart() {
        assertEquals(
            AppRoute.CATALOG,
            destinationAfterAuthentication(null, Role.CUSTOMER),
        )
    }

    @Test
    fun clearedSessionReturnsToLogin() {
        assertEquals(
            AppRoute.LOGIN,
            destinationAfterSessionChange(requestedRoute = null, role = null),
        )
    }
}
