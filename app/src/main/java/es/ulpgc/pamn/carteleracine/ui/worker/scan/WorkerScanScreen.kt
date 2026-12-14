package es.ulpgc.pamn.carteleracine.ui.worker.scan

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton

@Composable
fun WorkerScanScreen(
    viewModel: WorkerScanViewModel,
    onLoginRequired: () -> Unit,
    onRoleHome: () -> Unit,
    onResult: () -> Unit,
    onAforo: () -> Unit,
    onAccount: () -> Unit = {},
    scanner: @Composable (Boolean, (String) -> Unit) -> Unit = { enabled, onQrCode ->
        QrScannerView(enabled = enabled, onQrCode = onQrCode)
    },
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val hasCamera = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val permanentlyDenied = !granted && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        viewModel.onPermission(
            when {
                granted -> CameraPermission.GRANTED
                permanentlyDenied -> CameraPermission.DENIED_PERMANENT
                else -> CameraPermission.DENIED_CAN_ASK
            },
        )
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.onPermission(CameraPermission.GRANTED)
    }

    LaunchedEffect(Unit) {
        viewModel.navigation.collect { destination ->
            viewModel.consumeNavigation()
            when (destination) {
                ScanNavigation.LOGIN -> onLoginRequired()
                ScanNavigation.ROLE_HOME -> onRoleHome()
                null -> Unit
            }
        }
    }

    LaunchedEffect(state.phase) {
        if (state.phase != ScanPhase.SCANNING && state.phase != ScanPhase.VALIDATING) onResult()
    }

    WorkerScanContent(
        state = state,
        hasCamera = hasCamera,
        onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onOpenSettings = {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        },
        scanner = scanner,
        onQrCode = viewModel::onQrDetected,
        onAforo = onAforo,
        onAccount = onAccount,
    )
}

/** Contenido sin estado de la pantalla de escaneo; se prueba sin cámara ni permisos. */
@Composable
internal fun WorkerScanContent(
    state: WorkerScanUiState,
    hasCamera: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    scanner: @Composable (Boolean, (String) -> Unit) -> Unit,
    onQrCode: (String) -> Unit,
    onAforo: () -> Unit,
    onAccount: () -> Unit = {},
) {
    when {
        !hasCamera -> ScanMessage(stringResource(R.string.scan_camera_unavailable))
        state.permission != CameraPermission.GRANTED -> PermissionContent(
            permission = state.permission,
            onRequest = onRequestPermission,
            onOpenSettings = onOpenSettings,
        )
        else -> ScanContent(
            validating = state.phase == ScanPhase.VALIDATING,
            scanning = state.phase == ScanPhase.SCANNING,
            scanner = scanner,
            onQrCode = onQrCode,
            onAforo = onAforo,
            onAccount = onAccount,
        )
    }
}

@Composable
private fun ScanContent(
    validating: Boolean,
    scanning: Boolean,
    scanner: @Composable (Boolean, (String) -> Unit) -> Unit,
    onQrCode: (String) -> Unit,
    onAforo: () -> Unit,
    onAccount: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        scanner(scanning, onQrCode)
        // Franja oscura para leer la cabecera sobre la imagen de la cámara
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
                .statusBarsPadding()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.scan_instruction),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            OutlinedButton(onClick = onAforo, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Groups, contentDescription = null)
                Text(
                    text = stringResource(R.string.occupancy_sessions_title),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            FilledTonalIconButton(onClick = onAccount, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Person, contentDescription = stringResource(R.string.account_open))
            }
        }
        if (validating) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Text(stringResource(R.string.scan_validating))
            }
        }
    }
}

@Composable
private fun PermissionContent(
    permission: CameraPermission,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val needsSettings = permission == CameraPermission.DENIED_PERMANENT
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.scan_permission_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = stringResource(
                if (needsSettings) R.string.scan_permission_denied
                else R.string.scan_permission_explanation,
            ),
            modifier = Modifier.padding(vertical = 16.dp),
        )
        PrimaryButton(
            text = stringResource(
                if (needsSettings) R.string.scan_open_settings
                else R.string.scan_permission_allow,
            ),
            onClick = if (needsSettings) onOpenSettings else onRequest,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ScanMessage(message: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(message, style = MaterialTheme.typography.bodyLarge)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
