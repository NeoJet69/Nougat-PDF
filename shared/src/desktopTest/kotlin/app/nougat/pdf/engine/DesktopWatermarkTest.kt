package app.nougat.pdf.engine

import kotlinx.coroutines.test.runTest
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopWatermarkTest {
    private val dir = createTempDirectory("nougat-wm").toFile()
    private val engine = DesktopPdfEngine()

    private suspend fun sample(pages: Int = 3): String {
        val pdf = File(dir, "doc-$pages.pdf").path
        engine.create(pdf) { doc -> repeat(pages) { doc.insertBlankPage(doc.pageCount, A4_WIDTH, A4_HEIGHT) } }
        return pdf
    }

    @Test
    fun text_watermark_lands_on_the_chosen_pages_only() = runTest {
        val src = sample()
        val dst = File(dir, "wm.pdf").path
        engine.edit(src, null, dst) { it.addWatermark(Watermark(text = "CONFIDENTIEL"), listOf(0, 2)) }
        Loader.loadPDF(File(dst)).use { doc ->
            // Texte penche : on enleve les retours a la ligne que PDFBox insere entre les lettres.
            fun page(n: Int) = PDFTextStripper().apply { startPage = n; endPage = n }.getText(doc).filter { it.isLetter() }
            assertTrue(page(1).contains("CONFIDENTIEL"), page(1))
            assertFalse(page(2).contains("CONFIDENTIEL"), page(2))
            assertTrue(page(3).contains("CONFIDENTIEL"), page(3))
        }
    }

    @Test
    fun image_and_pdf_page_watermarks_are_drawn() = runTest {
        val png = File(dir, "logo.png").also { ImageIO.write(BufferedImage(40, 20, BufferedImage.TYPE_INT_ARGB), "png", it) }
        val letterhead = File(dir, "entete.pdf").path
        engine.create(letterhead) { doc ->
            doc.insertBlankPage(0, A4_WIDTH, A4_HEIGHT)
            doc.draw(0) { it.text(50f, 800f, "Papier a en-tete", 14f, 0xFF000000.toInt()) }
        }
        val dst = File(dir, "wm2.pdf").path
        engine.edit(sample(1), null, dst) {
            it.addWatermark(Watermark(kind = WatermarkKind.Image, path = png.path, position = WatermarkPosition.Tiled), emptyList())
            it.addWatermark(Watermark(kind = WatermarkKind.PdfPage, path = letterhead, position = WatermarkPosition.Center, scale = 1f), emptyList())
        }
        Loader.loadPDF(File(dst)).use { doc ->
            assertTrue(PDFTextStripper().getText(doc).contains("Papier a en-tete"))
            assertTrue(doc.getPage(0).resources.xObjectNames.count() >= 2)
        }
    }

    @Test
    fun rights_without_open_password_limit_copy_but_open_freely() = runTest {
        val dst = File(dir, "limited.pdf").path
        engine.edit(sample(1), null, dst) { it.setProtection(PdfProtection(null, allowPrint = true, allowCopy = false, allowEdit = false)) }
        Loader.loadPDF(File(dst)).use { doc ->
            assertTrue(doc.isEncrypted)
            val p = doc.currentAccessPermission
            assertFalse(p.isOwnerPermission)
            assertTrue(p.canPrint())
            assertFalse(p.canExtractContent())
            assertFalse(p.canModify())
        }
        // Modifier le document dans Nougat garde les limites.
        val again = File(dir, "limited2.pdf").path
        engine.edit(dst, null, again) { it.addWatermark(Watermark(text = "COPIE"), emptyList()) }
        Loader.loadPDF(File(again)).use { doc -> assertFalse(doc.currentAccessPermission.canExtractContent()) }
    }

    @Test
    fun open_password_with_full_rights_still_works() = runTest {
        val dst = File(dir, "pwd.pdf").path
        engine.edit(sample(1), null, dst) { it.setProtection(PdfProtection("secret")) }
        Loader.loadPDF(File(dst), "secret").use { doc -> assertTrue(doc.currentAccessPermission.isOwnerPermission) }
        val clear = File(dir, "clear.pdf").path
        engine.edit(dst, "secret", clear) { it.setProtection(null) }
        Loader.loadPDF(File(clear)).use { doc -> assertFalse(doc.isEncrypted) }
    }

    @Test
    fun page_ranges_parse_like_a_print_dialog() {
        assertEquals(listOf(0, 1, 2, 4), PageRanges.parse("1-3, 5", 6))
        assertEquals(listOf(4, 5), PageRanges.parse("5-", 6))
        assertEquals(emptyList(), PageRanges.parse("  ", 6))
        assertNull(PageRanges.parse("7", 6))
        assertNull(PageRanges.parse("3-1", 6))
    }

    @Test
    fun layout_keeps_corners_inside_the_page() {
        for (p in WatermarkPosition.entries) {
            for (f in WatermarkLayout.frames(p, 0.3f, 595f, 842f, 100f, 50f)) {
                if (p == WatermarkPosition.Tiled || p == WatermarkPosition.Diagonal) continue
                assertTrue(f.cx - f.width / 2 >= 0f && f.cx + f.width / 2 <= 595f, "$p $f")
                assertTrue(f.cy - f.height / 2 >= 0f && f.cy + f.height / 2 <= 842f, "$p $f")
            }
        }
    }
}
