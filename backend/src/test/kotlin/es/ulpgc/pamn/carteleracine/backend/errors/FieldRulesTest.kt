package es.ulpgc.pamn.carteleracine.backend.errors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FieldRulesTest {

    @Test
    fun `minLength accepts the exact limit and rejects one less`() {
        assertTrue(fieldRules { minLength("password", "a".repeat(8), 8) }.isEmpty())
        assertEquals(listOf("password"), fieldRules { minLength("password", "a".repeat(7), 8) }.map { it.field })
    }

    @Test
    fun `maxLength accepts 128 and rejects 129`() {
        assertTrue(fieldRules { maxLength("password", "a".repeat(128), 128) }.isEmpty())
        assertEquals(1, fieldRules { maxLength("password", "a".repeat(129), 128) }.size)
    }

    @Test
    fun `notBlank rejects empty and whitespace-only text`() {
        assertEquals(1, fieldRules { notBlank("name", "") }.size)
        assertEquals(1, fieldRules { notBlank("name", "   ") }.size)
        assertTrue(fieldRules { notBlank("name", " Ana ") }.isEmpty())
    }

    @Test
    fun `email accepts a basic address and rejects malformed ones`() {
        assertTrue(fieldRules { email("email", "ana@example.com") }.isEmpty())
        listOf("ana", "ana@", "@example.com", "ana@example", "ana @example.com", "ana@@example.com")
            .forEach { assertEquals(1, fieldRules { email("email", it) }.size, "debería rechazar «$it»") }
    }

    @Test
    fun `uuid accepts the canonical form and rejects anything else`() {
        assertTrue(fieldRules { uuid("seatIds[0]", "a0000000-0000-0000-0000-000000000011") }.isEmpty())
        assertTrue(fieldRules { uuid("seatIds[0]", "A0000000-0000-0000-0000-00000000001F") }.isEmpty())
        listOf("abc", "1-1-1-1-1", "a0000000-0000-0000-0000-00000000001", "a0000000-0000-0000-0000-000000000011 ")
            .forEach { assertEquals(1, fieldRules { uuid("seatIds[0]", it) }.size, "debería rechazar «$it»") }
    }

    @Test
    fun `rules ignore missing values`() {
        assertTrue(fieldRules { minLength("a", null, 8); notBlank("b", null); email("c", null); uuid("d", null) }.isEmpty())
    }
}
