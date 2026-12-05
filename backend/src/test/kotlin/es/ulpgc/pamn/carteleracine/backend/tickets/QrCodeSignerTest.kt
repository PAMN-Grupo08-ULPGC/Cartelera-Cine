package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.support.TEST_QR_SECRET
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Escenario 8 de la spec 004: el QR identifica su entrada y una firma alterada no pasa (RNF-05). */
class QrCodeSignerTest {

    private val signer = QrCodeSigner(TEST_QR_SECRET)
    private val ticketId = UUID.fromString("3f2b8c1e-7a4d-4e9b-9c2a-1d5e6f708192")

    @Test
    fun `a signed QR is verified and gives back its ticket id`() {
        val qrCode = signer.sign(ticketId)
        assertTrue(qrCode.matches(Regex("""v1\.$ticketId\.[A-Za-z0-9_-]{43}""")), qrCode)
        assertEquals(ticketId, signer.verify(qrCode))
    }

    @Test
    fun `the same ticket always gives the same QR and different tickets give different ones`() {
        assertEquals(signer.sign(ticketId), signer.sign(ticketId))
        assertNotEquals(signer.sign(ticketId), signer.sign(UUID.randomUUID()))
    }

    @Test
    fun `changing any character makes the QR invalid`() {
        val qrCode = signer.sign(ticketId)
        for (position in qrCode.indices) {
            val replacement = if (qrCode[position] == 'a') 'b' else 'a'
            val altered = qrCode.replaceRange(position, position + 1, replacement.toString())
            assertNull(signer.verify(altered), "posición $position: $altered")
        }
    }

    @Test
    fun `a QR signed with another key is rejected`() {
        val otherSigner = QrCodeSigner("otra-clave-distinta-con-mas-de-32-caracteres")
        assertNull(signer.verify(otherSigner.sign(ticketId)))
    }

    @Test
    fun `texts without the expected format are rejected`() {
        val signature = signer.sign(ticketId).substringAfterLast('.')
        val invalid = listOf(
            "v2.$ticketId.$signature", "$ticketId.$signature", "v1.$ticketId", "",
            "v1.no-es-un-uuid.$signature", "v1.$ticketId.$signature.extra",
        )
        for (qrCode in invalid) assertNull(signer.verify(qrCode), qrCode)
    }

    @Test
    fun `toString never shows the key`() {
        assertFalse(TEST_QR_SECRET in signer.toString())
    }
}
