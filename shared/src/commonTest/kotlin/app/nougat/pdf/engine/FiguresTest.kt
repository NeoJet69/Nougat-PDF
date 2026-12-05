package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FiguresTest {
    private fun line(text: String, top: Float, left: Float = 0.1f, size: Float = 11f) =
        TextBlock(0, text, NormRect(left, top, left + text.length * 0.01f, top + 0.015f), size, true, emptyList())

    @Test
    fun image_keeps_its_place_and_caption() {
        val blocks = listOf(
            line("Le texte avant la figure.", 0.1f),
            line("A", 0.3f, 0.3f, 8f), // etiquette dans le dessin
            line("Figure 2. Plan du rez-de-chaussée", 0.52f, 0.2f, 9f),
            line("Le texte apres la figure.", 0.6f),
        )
        val image = PageImage(NormRect(0.2f, 0.2f, 0.8f, 0.5f), "images/page1-1.jpg")
        val md = PdfToMarkdown.convert(listOf(PageLines(blocks, 595f, 842f, listOf(image))))
        val expected = "Le texte avant la figure.\n\n![Figure 2. Plan du rez-de-chaussée](images/page1-1.jpg)\n*Figure 2. Plan du rez-de-chaussée*\n\nLe texte apres la figure."
        assertTrue(md.contains(expected), md)
        assertFalse(md.contains("\nA\n"), md)
    }

    @Test
    fun background_image_under_text_is_left_out() {
        val blocks = (0 until 12).map { line("Ligne de texte numero $it posee sur un fond", 0.2f + it * 0.02f) }
        val image = PageImage(NormRect(0.05f, 0.18f, 0.6f, 0.5f), "images/page1-1.jpg")
        val md = PdfToMarkdown.convert(listOf(PageLines(blocks, 595f, 842f, listOf(image))))
        assertFalse(md.contains("images/"), md)
        assertTrue(md.contains("numero 11"), md)
    }

    @Test
    fun logo_on_every_page_is_left_out() {
        val pages = (0 until 4).map { p ->
            PageLines(listOf(line("Texte de la page $p.", 0.5f)), 595f, 842f, listOf(PageImage(NormRect(0.1f, 0.02f, 0.3f, 0.1f), "images/page${p + 1}-1.jpg")))
        }
        assertFalse(PdfToMarkdown.convert(pages).contains("images/"))
    }

    @Test
    fun parser_and_epub_show_the_figure() {
        val blocks = MarkdownParser.parse("Avant.\n\n![Fig. 1](images/page1-1.jpg)\n*Fig. 1 La maison*\n\nApres.")
        val image = blocks.filterIsInstance<MdBlock.Image>().single()
        assertEquals("images/page1-1.jpg", image.src)
        assertEquals("Fig. 1 La maison", image.caption.joinToString("") { it.text })
        val html = EpubWriter.html(blocks, setOf("page1-1.jpg"))
        assertTrue(html.contains("<figure><img src=\"images/page1-1.jpg\" alt=\"Fig. 1\"/><figcaption>Fig. 1 La maison</figcaption></figure>"), html)
        assertTrue(EpubWriter.html(blocks).contains("<p class=\"caption\">"))
        assertTrue(Figures.worthKeeping(NormRect(0.1f, 0.1f, 0.5f, 0.4f)))
        assertFalse(Figures.worthKeeping(NormRect(0f, 0f, 1f, 1f)))
    }
}
