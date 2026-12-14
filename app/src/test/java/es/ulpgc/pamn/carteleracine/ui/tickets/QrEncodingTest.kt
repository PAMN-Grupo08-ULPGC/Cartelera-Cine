package es.ulpgc.pamn.carteleracine.ui.tickets

import com.google.zxing.common.BitMatrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrEncodingTest {
    @Test fun `codifica un contenido como matriz cuadrada con modulos`() {
        val matrix = encodeQr("v1.t1.firma")
        assertNotNull(matrix)
        val qr = matrix!!
        assertEquals(qr.width, qr.height)
        assertTrue(qr.asText().contains("1"))
    }

    @Test fun `contenidos distintos dan matrices distintas`() {
        assertNotEquals(encodeQr("uno")!!.asText(), encodeQr("dos")!!.asText())
    }
}

private fun BitMatrix.asText(): String = (0 until height).joinToString("\n") { y ->
    (0 until width).joinToString("") { x -> if (this[x, y]) "1" else "0" }
}
