package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class TextSelectTest {
    private fun b(text: String, left: Float, top: Float, right: Float) =
        TextBlock(0, text, NormRect(left, top, right, top + 0.02f), 11f, true, emptyList())

    // Deux colonnes sur la meme rangee, puis une ligne pleine largeur.
    private val blocks = listOf(
        b("Titre", 0.1f, 0.10f, 0.5f),
        b("Gauche une", 0.1f, 0.20f, 0.45f),
        b("Droite une", 0.55f, 0.20f, 0.9f),
        b("Ligne finale", 0.1f, 0.30f, 0.9f),
    )

    @Test
    fun selection_follows_reading_order_between_the_two_points() {
        val sel = ZoneText.selectBetween(blocks, 0.2f, 0.21f, 0.6f, 0.31f)
        assertEquals(listOf("Gauche une", "Droite une", "Ligne finale"), sel.map { it.text })
        assertEquals("Gauche une Droite une\nLigne finale", ZoneText.joined(sel))
    }

    @Test
    fun dragging_upwards_selects_the_same_lines() {
        val sel = ZoneText.selectBetween(blocks, 0.6f, 0.31f, 0.2f, 0.11f)
        assertEquals(listOf("Titre", "Gauche une", "Droite une", "Ligne finale"), sel.map { it.text })
    }

    @Test
    fun empty_page_selects_nothing() {
        assertEquals(emptyList(), ZoneText.selectBetween(emptyList(), 0f, 0f, 1f, 1f))
        assertEquals("", ZoneText.joined(emptyList()))
    }
}
