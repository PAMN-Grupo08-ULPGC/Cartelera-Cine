package es.ulpgc.pamn.carteleracine.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import es.ulpgc.pamn.carteleracine.R

/** Pestañas principales de la app (prototipos 01, 02 y 05). */
enum class MainTab(val route: String, @param:StringRes val labelRes: Int, val icon: ImageVector) {
    CATALOG(AppRoute.CATALOG, R.string.nav_catalog, Icons.Outlined.Movie),
    TICKETS(AppRoute.UPCOMING_TICKETS, R.string.nav_tickets, Icons.Outlined.ConfirmationNumber),
    PROFILE(AppRoute.PROFILE, R.string.nav_profile, Icons.Outlined.Person),
}

/** Pestaña a la que pertenece una ruta, o null si la ruta no muestra la barra inferior. */
fun mainTabFor(route: String?): MainTab? = when (route) {
    AppRoute.CATALOG -> MainTab.CATALOG
    AppRoute.UPCOMING_TICKETS, AppRoute.PURCHASE_HISTORY -> MainTab.TICKETS
    AppRoute.PROFILE -> MainTab.PROFILE
    else -> null
}

@Composable
fun MainBottomBar(selected: MainTab, onTabSelected: (MainTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        MainTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { if (tab != selected) onTabSelected(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.labelRes)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
