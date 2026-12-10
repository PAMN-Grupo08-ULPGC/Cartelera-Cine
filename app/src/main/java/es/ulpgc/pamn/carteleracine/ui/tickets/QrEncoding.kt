package es.ulpgc.pamn.carteleracine.ui.tickets

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter

/** Codifica [content] como un QR cuadrado. Devuelve `null` si el contenido no cabe o falla. */
internal fun encodeQr(content: String, size: Int = 256): BitMatrix? = runCatching {
    QRCodeWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        size,
        size,
        mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.CHARACTER_SET to "UTF-8"),
    )
}.getOrNull()
