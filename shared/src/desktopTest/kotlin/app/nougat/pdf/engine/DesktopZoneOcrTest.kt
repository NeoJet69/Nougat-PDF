package app.nougat.pdf.engine

import kotlinx.coroutines.test.runTest
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopZoneOcrTest {
    @Test
    fun real_text_in_the_frame_is_taken_line_by_line() {
        fun b(t: String, l: Float, top: Float) = TextBlock(0, t, NormRect(l, top, l + 0.2f, top + 0.02f), 11f, true, emptyList())
        val blocks = listOf(b("Total", 0.1f, 0.5f), b("CHF 120.00", 0.35f, 0.5f), b("TVA 8.1 %", 0.1f, 0.53f), b("Hors cadre", 0.1f, 0.9f))
        assertEquals("Total CHF 120.00\nTVA 8.1 %", ZoneText.fromBlocks(blocks, NormRect(0f, 0.45f, 1f, 0.6f)))
    }

    @Test
    fun an_image_area_is_recognized_by_tesseract() = runTest {
        val engine = DesktopPdfEngine()
        if (engine.ocrLanguages.isEmpty()) return@runTest
        val img = BufferedImage(900, 140, BufferedImage.TYPE_BYTE_GRAY)
        img.createGraphics().apply {
            color = Color.WHITE; fillRect(0, 0, 900, 140)
            color = Color.BLACK; font = Font(Font.SANS_SERIF, Font.PLAIN, 56)
            setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            drawString("Facture 2026", 40, 95)
            dispose()
        }
        val gray = ByteArray(900 * 140) { i -> img.raster.getSample(i % 900, i / 900, 0).toByte() }
        val text = engine.recognizeImage(900, 140, gray, 300, listOf("fra", "eng")).orEmpty()
        assertTrue(text.contains("Facture") && text.contains("2026"), text)
    }
}
