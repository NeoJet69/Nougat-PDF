package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarkdownCleanupTest {
    private fun line(page: Int, text: String, top: Float, size: Float = 11f) =
        TextBlock(page, text, NormRect(0.1f, top, 0.1f + text.length * 0.01f, top + 0.015f), size, true, emptyList())

    private fun pages(n: Int, body: (Int) -> List<TextBlock>) = (0 until n).map { i -> PageLines(body(i), 595f, 842f) }

    @Test
    fun repeated_header_and_page_numbers_are_removed() {
        val doc = pages(4) { i ->
            listOf(
                line(i, "Rapport annuel 2026", 0.03f),
                line(i, "Texte du corps de la page ${i + 1}.", 0.4f),
                line(i, "Page ${i + 1} sur 4", 0.95f),
            )
        }
        val furniture = PageFurniture.detect(doc)
        assertEquals(8, furniture.size)
        val md = PdfToMarkdown.convert(doc)
        assertFalse(md.contains("Rapport annuel"), md)
        assertFalse(md.contains("sur 4"), md)
        assertTrue(md.contains("Texte du corps de la page 3."), md)
    }

    @Test
    fun short_documents_keep_everything() {
        val doc = pages(2) { i -> listOf(line(i, "En-tete", 0.03f), line(i, "Corps.", 0.4f)) }
        assertTrue(PageFurniture.detect(doc).isEmpty())
    }

    @Test
    fun sentence_cut_by_a_page_break_is_joined() {
        assertTrue(PdfToMarkdown.continuesAcrossPages("Le chantier commence le", "lundi matin."))
        assertFalse(PdfToMarkdown.continuesAcrossPages("Le chantier est fini.", "lundi matin."))
        assertEquals("Le chantier commence lundi.", PdfToMarkdown.joinAcrossPages("Le chantier com-", "mence lundi."))
        assertEquals("un deux trois", PdfToMarkdown.joinAcrossPages("un deux", "trois"))
        val doc = listOf(
            PageLines(listOf(line(0, "La facture doit etre payee avant le", 0.5f)), 595f, 842f),
            PageLines(listOf(line(1, "trente novembre.", 0.1f)), 595f, 842f),
        )
        assertEquals("La facture doit etre payee avant le trente novembre.\n", PdfToMarkdown.convert(doc))
    }

    @Test
    fun roman_page_numbers_are_dropped() {
        val doc = listOf(PageLines(listOf(line(0, "Introduction au livre.", 0.3f), line(0, "xii", 0.6f)), 595f, 842f))
        assertEquals("Introduction au livre.\n", PdfToMarkdown.convert(doc))
    }

    @Test
    fun crc32_matches_the_reference_value() {
        assertEquals(0xCBF43926.toInt(), StoredZip.crc32("123456789".encodeToByteArray()))
    }

    @Test
    fun epub_is_a_zip_with_mimetype_first_and_one_chapter_per_heading() {
        val bytes = EpubWriter.build("# Un\n\nTexte & co.\n\n# Deux\n\n- a\n- b\n", "Livre <test>", "fr", "42")
        // Signature ZIP, puis le nom du premier fichier : « mimetype ».
        assertEquals(0x50, bytes[0].toInt())
        assertEquals(0x4B, bytes[1].toInt())
        assertEquals("mimetype", bytes.copyOfRange(30, 38).decodeToString())
        val text = bytes.decodeToString()
        assertTrue(text.contains("chap1.xhtml") && text.contains("chap2.xhtml"))
        assertTrue(text.contains("Texte &amp; co."))
        assertTrue(text.contains("Livre &lt;test&gt;"))
        assertTrue(text.contains("<ul>") && text.contains("<li>a</li>"))
    }
}
