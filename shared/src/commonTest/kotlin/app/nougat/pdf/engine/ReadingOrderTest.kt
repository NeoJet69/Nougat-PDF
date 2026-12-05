package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReadingOrderTest {
    private fun line(text: String, left: Float, right: Float, top: Float, size: Float = 10f) =
        TextBlock(0, text, NormRect(left, top, right, top + 0.012f), size, true, emptyList())

    /** Titre sur toute la largeur, puis deux colonnes de texte aux lignes alignees. */
    private fun twoColumns(): List<TextBlock> {
        val out = ArrayList<TextBlock>()
        out.add(line("Un titre au-dessus des deux colonnes", 0.2f, 0.8f, 0.05f, 18f))
        for (k in 0 until 6) {
            val top = 0.15f + k * 0.016f
            out.add(line("gauche $k le texte suivi de la colonne", 0.08f, 0.46f, top))
            out.add(line("droite $k le texte suivi de la colonne", 0.54f, 0.92f, top))
        }
        return out
    }

    @Test
    fun two_columns_are_read_one_after_the_other() {
        val regions = ReadingOrder.regions(twoColumns(), 595f, 842f)
        assertEquals(3, regions.size)
        assertTrue(regions[1].all { it.text.startsWith("gauche") })
        assertTrue(regions[2].all { it.text.startsWith("droite") })
    }

    @Test
    fun markdown_keeps_columns_apart_and_not_as_a_table() {
        val md = PdfToMarkdown.convert(listOf(PageLines(twoColumns(), 595f, 842f)))
        assertFalse(md.contains("|"), md)
        assertTrue(md.indexOf("gauche 5") < md.indexOf("droite 0"), md)
    }

    @Test
    fun table_with_short_cells_is_not_cut_into_columns() {
        val rows = (0 until 4).flatMap { k ->
            val top = 0.2f + k * 0.016f
            listOf(line("Article $k", 0.1f, 0.25f, top), line("12.50", 0.7f, 0.78f, top))
        }
        assertEquals(1, ReadingOrder.regions(rows, 595f, 842f).size)
        assertTrue(PdfToMarkdown.convert(listOf(PageLines(rows, 595f, 842f))).contains("| Article 0 | 12.50 |"))
    }
}
