package es.ulpgc.pamn.carteleracine.ui.catalog

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

private const val PREFS = "catalog_prefs"
private const val KEY_ASKED = "location_permission_asked"

/**
 * Pide el permiso de ubicación la primera vez que se abre la cartelera (RF-13).
 * Si se deniega, la marca guardada evita insistir en cada apertura.
 */
@Composable
fun RequestLocationPermission(onResult: (granted: Boolean) -> Unit) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val granted = hasLocationPermission(context)
    val alreadyAsked = remember { preferences.getBoolean(KEY_ASKED, false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result -> onResult(result.values.any { it }) }

    LaunchedEffect(granted, alreadyAsked) {
        if (!granted && !alreadyAsked) {
            preferences.edit().putBoolean(KEY_ASKED, true).apply()
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
