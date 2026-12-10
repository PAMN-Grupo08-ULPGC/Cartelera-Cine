package es.ulpgc.pamn.carteleracine.support

import android.Manifest
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Concede el permiso de ubicación antes de lanzar la actividad, para que el
 * diálogo del sistema no interfiera con las pruebas de interfaz. El caso de
 * permiso denegado (CP-12) se comprueba a mano.
 */
class GrantLocationPermissionRule : TestWatcher() {
    override fun starting(description: Description) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        runCatching {
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
        }
    }
}
