package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FormulasTest {
    private fun block(text: String, left: Float, right: Float, top: Float, size: Float = 11f, font: String? = "CMR10") =
        TextBlock(0, text, NormRect(left, top, right, top + 0.015f), size, true, emptyList(), fontName = font)

    @Test
    fun symbols_become_latex() {
        assertEquals("\\sum_{i} x_{i} \\leq \\alpha", Formulas.latex("∑${Scripts.SUB_OPEN}i${Scripts.SUB_CLOSE} x${Scripts.SUB_OPEN}i${Scripts.SUB_CLOSE} ≤ α"))
        assertEquals("\\alpha x", Formulas.latex("αx"))
        assertTrue(Formulas.isMath(block("x", 0f, 0.1f, 0f, font = "CMMI10")))
        assertFalse(Formulas.isMath(block("•", 0f, 0.1f, 0f, font = "Symbol")))
        assertFalse(Formulas.isMath(block("Le prix est de 5 francs.", 0f, 0.5f, 0f)))
    }

    @Test
    fun formula_alone_is_a_display_formula() {
        // « E = mc² » : E et mc en police mathematique, = en romain, 2 en exposant.
        val blocks = listOf(
            block("E", 0.40f, 0.42f, 0.30f, font = "CMMI10"),
            block("=", 0.43f, 0.45f, 0.30f),
            block("mc", 0.46f, 0.50f, 0.30f, font = "CMMI10"),
            block("2", 0.501f, 0.51f, 0.297f, 7f, font = "CMR7"),
            block("(1)", 0.85f, 0.88f, 0.30f),
        )
        val md = PdfToMarkdown.convert(listOf(PageLines(blocks, 595f, 842f)))
        assertTrue(md.contains("$\$E = mc^{2} \\qquad (1)$$"), md)
        val math = MarkdownParser.parse(md).filterIsInstance<MdBlock.Math>().single()
        assertEquals("E = mc^{2} \\qquad (1)", math.latex)
    }

    @Test
    fun formula_in_a_sentence_stays_inline_and_dollars_are_protected() {
        val blocks = listOf(
            block("Pour tout", 0.1f, 0.2f, 0.3f),
            block("x ∈ ℝ", 0.205f, 0.27f, 0.3f, font = "CambriaMath"),
            block("on paie 5$.", 0.275f, 0.4f, 0.3f),
        )
        val md = PdfToMarkdown.convert(listOf(PageLines(blocks, 595f, 842f)))
        assertTrue(md.contains("Pour tout \$x \\in \\mathbb{R}$ on paie 5\\$."), md)
        val spans = MarkdownParser.parse(md).filterIsInstance<MdBlock.Paragraph>().single().spans
        assertEquals("x \\in \\mathbb{R}", spans.single { it.math != null }.math)
        assertTrue(spans.joinToString("") { it.text }.endsWith("on paie 5$."))
    }

    @Test
    fun mathml_for_the_epub() {
        val ml = Formulas.mathml("\\sum_{i} x^{2} \\leq \\alpha", display = true)
        assertTrue(ml.startsWith("<math xmlns=\"http://www.w3.org/1998/Math/MathML\" display=\"block\""), ml)
        assertTrue(ml.contains("<msub><mo>∑</mo><mrow><mi>i</mi></mrow></msub>"), ml)
        assertTrue(ml.contains("<msup><mi>x</mi><mrow><mn>2</mn></mrow></msup>"), ml)
        assertTrue(ml.contains("<mo>≤</mo><mi>α</mi>"), ml)
        val epub = EpubWriter.build("# Titre\n\n$\$x^{2}$$\n\nTexte.", "Livre", "fr", "1").decodeToString()
        assertTrue(epub.contains("properties=\"mathml\""), "manifeste MathML")
    }
}
