package es.ulpgc.pamn.carteleracine.ui.worker.scan

import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/** Lee un QR de un fotograma; se puede sustituir en los tests. */
interface QrAnalyzer {
    /** [onQrCode] se llama con el primer QR legible; el analizador cierra [image]. */
    fun analyze(image: ImageProxy, onQrCode: (String) -> Unit)
}

/** Implementación con ML Kit (modelo empaquetado, sin conexión ni Play Services). */
class MlKitQrAnalyzer : QrAnalyzer {
    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build(),
    )

    @ExperimentalGetImage
    override fun analyze(image: ImageProxy, onQrCode: (String) -> Unit) {
        val mediaImage = image.image
        if (mediaImage == null) {
            image.close()
            return
        }
        scanner.process(InputImage.fromMediaImage(mediaImage, image.imageInfo.rotationDegrees))
            .addOnSuccessListener { codes ->
                codes.firstNotNullOfOrNull { it.rawValue }?.let(onQrCode)
            }
            .addOnCompleteListener { image.close() }
    }
}
