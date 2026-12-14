package es.ulpgc.pamn.carteleracine.ui.navigation

import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationAccessTest {
    @Test
    fun initialRouteDependsOnRole() {
        assertEquals(AppRoute.CATALOG, initialRouteFor(null))
        assertEquals(AppRoute.CATALOG, initialRouteFor(Role.CUSTOMER))
        assertEquals(AppRoute.WORKER_SCAN, initialRouteFor(Role.WORKER))
    }

    @Test
    fun publicRoutesAreAvailableWithoutSession() {
        listOf(AppRoute.CATALOG, AppRoute.LOGIN, AppRoute.REGISTER, AppRoute.PASSWORD_RESET, AppRoute.NEW_PASSWORD)
            .forEach { assertTrue(canAccessRoute(it, null)) }
    }

    @Test
    fun customerCannotOpenWorkerRoutes() {
        assertTrue(canAccessRoute(AppRoute.movieDetail("demo"), Role.CUSTOMER))
        assertFalse(canAccessRoute(AppRoute.WORKER_SCAN, Role.CUSTOMER))
        assertFalse(canAccessRoute(AppRoute.VALIDATION_RESULT, Role.CUSTOMER))
        assertFalse(canAccessRoute(AppRoute.occupancy("demo"), Role.CUSTOMER))
        assertFalse(canAccessRoute(AppRoute.WORKER_OCCUPANCY, Role.CUSTOMER))
    }

    @Test
    fun workerCannotOpenCustomerRoutes() {
        assertTrue(canAccessRoute(AppRoute.WORKER_SCAN, Role.WORKER))
        assertTrue(canAccessRoute(AppRoute.occupancy("demo"), Role.WORKER))
        assertTrue(canAccessRoute(AppRoute.WORKER_OCCUPANCY, Role.WORKER))
        assertFalse(canAccessRoute(AppRoute.movieDetail("demo"), Role.WORKER))
        assertFalse(canAccessRoute(AppRoute.UPCOMING_TICKETS, Role.WORKER))
    }

    @Test
    fun guestCanStartMovieDetailButCannotOpenPrivateRoutes() {
        val movieDetail = AppRoute.movieDetail("movie-123")

        assertTrue(canShowCatalogLink(movieDetail, null))
        assertFalse(canAccessRoute(movieDetail, null))
        assertFalse(canShowCatalogLink(AppRoute.WORKER_SCAN, null))
        assertFalse(canAccessRoute(AppRoute.WORKER_OCCUPANCY, null))
    }

    @Test
    fun profileRequiresCustomerOrWorkerRole() {
        assertTrue(canAccessRoute(AppRoute.PROFILE, Role.CUSTOMER))
        assertTrue(canAccessRoute(AppRoute.PROFILE, Role.WORKER))
        assertFalse(canAccessRoute(AppRoute.PROFILE, null))
        assertFalse(canAccessRoute(AppRoute.PROFILE, Role.ADMIN))
    }

    @Test
    fun notificationTicketRouteRequiresCustomerSession() {
        assertEquals(AppRoute.ticketDetail("t1"), ticketRouteFromNotification("t1", Role.CUSTOMER))
        assertNull(ticketRouteFromNotification("t1", null))
        assertNull(ticketRouteFromNotification("t1", Role.WORKER))
        assertNull(ticketRouteFromNotification(null, Role.CUSTOMER))
    }
}
