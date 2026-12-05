package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OutlineMarkdownTest {
    private fun line(page: Int, text: String, top: Float, size: Float = 11f) =
        TextBlock(page, text, NormRect(0.1f, top, 0.1f + text.length * 0.01f, top + 0.015f), size, true, emptyList())

    private val pages = listOf(
        PageLines(listOf(line(0, "Introduction", 0.1f, 12f), line(0, "Le texte de la premiere partie.", 0.2f), line(0, "Une note en gras", 0.3f, 20f)), 595f, 842f),
        PageLines(listOf(line(1, "Le texte de la suite sans titre.", 0.2f)), 595f, 842f),
    )

    @Test
    fun bookmarks_become_headings() {
        val outline = listOf(OutlineEntry("Introduction", 0, 0), OutlineEntry("Méthode", 1, 1))
        val md = PdfToMarkdown.convert(pages, outline = outline)
        assertTrue(md.contains("# Introduction\n"), md)
        // Pas trouve sur la page : ajoute en haut de la page.
        assertTrue(md.contains("## Méthode\n\nLe texte de la suite"), md)
        // Un grand texte sans signet ne coupe plus les chapitres.
        assertTrue(md.contains("### Une note en gras"), md)
    }

    @Test
    fun without_bookmarks_nothing_changes() {
        val md = PdfToMarkdown.convert(pages)
        assertTrue(md.contains("# Une note en gras"), md)
        assertFalse(md.contains("# Introduction"), md)
    }

    @Test
    fun epub_has_cover_author_and_images() {
        val epub = EpubWriter.build("# Titre\n\nTexte.", "Livre", "fr", "1", author = "Ada & Co", cover = byteArrayOf(1, 2, 3), images = mapOf("images/p1-1.jpg" to byteArrayOf(4)))
        val text = epub.decodeToString()
        assertTrue(text.contains("<dc:creator>Ada &amp; Co</dc:creator>"), "auteur")
        assertTrue(text.contains("properties=\"cover-image\""), "couverture")
        assertTrue(text.contains("OEBPS/images/p1-1.jpg"), "image")
        assertEquals(1, Regex("cover.xhtml\" media-type").findAll(text).count())
    }

    @Test
    fun image_rect_follows_page_rotation() {
        val g = PageGeometry(0f, 0f, 600f, 800f, 0)
        val r = g.imageRect(floatArrayOf(300f, 0f, 0f, 200f, 100f, 500f))
        assertEquals(NormRect(100f / 600f, 1f - 700f / 800f, 400f / 600f, 1f - 500f / 800f), r)
        val turned = PageGeometry(0f, 0f, 600f, 800f, 90).imageRect(floatArrayOf(600f, 0f, 0f, 800f, 0f, 0f))
        assertEquals(NormRect(0f, 0f, 1f, 1f), turned)
    }
}
