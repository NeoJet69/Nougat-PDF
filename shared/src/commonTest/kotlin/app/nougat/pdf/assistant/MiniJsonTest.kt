package app.nougat.pdf.assistant

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class MiniJsonTest {
    @Test
    fun round_trip_keeps_values() {
        val value = mapOf(
            "text" to "Guillemets \" barre \\ retour\n tab\t é 猫",
            "int" to 42L,
            "neg" to -3L,
            "dec" to 1.5,
            "ok" to true,
            "none" to null,
            "list" to listOf(1L, "deux", mapOf("trois" to 3L)),
        )
        assertEquals(value, MiniJson.parse(MiniJson.write(value)))
    }

    @Test
    fun reads_unicode_escapes_and_spaces() {
        assertEquals(mapOf("a" to listOf("é", 1e3)), MiniJson.parse(" { \"a\" : [ \"\\u00e9\" , 1e3 ] } "))
        assertEquals("1", MiniJson.write(1.0))
    }

    @Test
    fun rejects_broken_json() {
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("{\"a\":}") }
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("[1,2") }
        assertFailsWith<IllegalArgumentException> { MiniJson.parse("{} x") }
    }
}
