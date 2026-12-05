package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FootnotesTest {
    private fun block(text: String, left: Float, right: Float, top: Float, bottom: Float, size: Float) =
        TextBlock(0, text, NormRect(left, top, right, bottom), size, true, emptyList())

    /** « Le chantier commence lundi¹ et finit vendredi. » puis la note « 1 Selon la météo. » en bas. */
    private fun page(): List<TextBlock> = listOf(
        block("Le chantier commence lundi", 0.1f, 0.42f, 0.300f, 0.315f, 11f),
        block("1", 0.421f, 0.428f, 0.298f, 0.309f, 7f),
        block("et finit vendredi.", 0.435f, 0.62f, 0.300f, 0.315f, 11f),
        block("1", 0.1f, 0.106f, 0.900f, 0.908f, 6f),
        block("Selon la météo et la livraison", 0.11f, 0.4f, 0.900f, 0.911f, 8f),
        block("du béton.", 0.1f, 0.2f, 0.913f, 0.924f, 8f),
    )

    @Test
    fun superscript_is_glued_to_its_word() {
        val attached = Scripts.attach(page(), 595f, 842f)
        assertEquals("Le chantier commence lundi¹", Scripts.plain(attached.first().text))
        assertEquals("m² et CO₂", Scripts.plain("m${Scripts.SUP_OPEN}2${Scripts.SUP_CLOSE} et CO${Scripts.SUB_OPEN}2${Scripts.SUB_CLOSE}"))
    }

    @Test
    fun footnote_is_linked_to_its_call() {
        val md = PdfToMarkdown.convert(listOf(PageLines(page(), 595f, 842f)))
        assertTrue(md.contains("lundi[^1] et finit vendredi."), md)
        assertTrue(md.contains("[^1]: Selon la météo et la livraison du béton."), md)
        assertEquals(1, Regex("Selon").findAll(md).count(), md)
    }

    @Test
    fun small_numbered_lines_without_a_call_stay_in_the_text() {
        val blocks = listOf(
            block("Texte sans appel de note.", 0.1f, 0.5f, 0.3f, 0.315f, 11f),
            block("2 Ligne en petit en bas", 0.1f, 0.4f, 0.9f, 0.91f, 8f),
        )
        val md = PdfToMarkdown.convert(listOf(PageLines(blocks, 595f, 842f)))
        assertFalse(md.contains("[^"), md)
        assertTrue(md.contains("Ligne en petit"), md)
    }

    @Test
    fun epub_puts_the_note_in_an_aside_next_to_its_call() {
        val chapters = EpubWriter.placeNotes(EpubWriter.chapters(MarkdownParser.parse("# Un\n\nTexte[^1].\n\n# Deux\n\nAutre.\n\n[^1]: La note."), "Livre"))
        val first = EpubWriter.html(chapters.first().blocks)
        assertTrue(first.contains("epub:type=\"noteref\" href=\"#fn-1\""), first)
        assertTrue(first.contains("<aside epub:type=\"footnote\" id=\"fn-1\">"), first)
        assertFalse(EpubWriter.html(chapters.last().blocks).contains("aside"))
    }
}
