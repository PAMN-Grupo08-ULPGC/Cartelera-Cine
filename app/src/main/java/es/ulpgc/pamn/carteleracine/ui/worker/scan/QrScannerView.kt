package es.ulpgc.pamn.carteleracine.ui.worker.scan

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import es.ulpgc.pamn.carteleracine.R
import java.util.concurrent.Executors

/**
 * Vista previa de la cámara con lectura de QR. Solo se dibuja si el permiso
 * está concedido (lo comprueba la pantalla). [enabled] pausa la lectura sin
 * soltar la cámara, por ejemplo mientras se valida el código.
 */
@Composable
fun QrScannerView(
    enabled: Boolean,
    onQrCode: (String) -> Unit,
    modifier: Modifier = Modifier,
    analyzer: QrAnalyzer = remember { MlKitQrAnalyzer() },
    onCameraError: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            contentDescription = context.getString(R.string.scan_camera_preview)
        }
    }
    val isEnabled = rememberUpdatedState(enabled)
    val onCode = rememberUpdatedState(onQrCode)
    val onError = rememberUpdatedState(onCameraError)

    AndroidView(factory = { previewView }, modifier = modifier)

    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            val cameraProvider = future.get()
            provider = cameraProvider
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(executor) { image ->
                if (isEnabled.value) {
                    analyzer.analyze(image) { code -> onCode.value(code) }
                } else {
                    image.close()
                }
            }
            runCatching {
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            }.onFailure { onError.value() }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            provider?.unbindAll()
            executor.shutdown()
        }
    }
}
