package app.nougat.pdf.engine

import kotlinx.coroutines.test.runTest
import org.apache.pdfbox.Loader
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopManualCropTest {
    private val dir = createTempDirectory("nougat-crop").toFile()
    private val engine = DesktopPdfEngine()

    @Test
    fun manual_crop_keeps_the_chosen_frame_on_the_chosen_pages() = runTest {
        val src = File(dir, "doc.pdf").path
        engine.create(src) { doc -> repeat(2) { doc.insertBlankPage(doc.pageCount, A4_WIDTH, A4_HEIGHT) } }
        val dst = File(dir, "crop.pdf").path
        var count = 0
        // La moitie gauche, le haut de la page (y vers le bas a l'ecran).
        engine.edit(src, null, dst) { count = it.cropTo(listOf(1), NormRect(0f, 0f, 0.5f, 0.5f)) }
        assertEquals(1, count)
        Loader.loadPDF(File(dst)).use { doc ->
            assertEquals(A4_WIDTH, doc.getPage(0).cropBox.width, 0.5f)
            val box = doc.getPage(1).cropBox
            assertEquals(A4_WIDTH / 2, box.width, 0.5f)
            assertEquals(A4_HEIGHT / 2, box.height, 0.5f)
            assertEquals(A4_HEIGHT / 2, box.lowerLeftY, 0.5f)
        }
    }

    @Test
    fun manual_straighten_turns_the_text_by_the_chosen_angle() = runTest {
        val src = File(dir, "line.pdf").path
        engine.create(src) { doc ->
            doc.insertBlankPage(0, A4_WIDTH, A4_HEIGHT)
            doc.draw(0) { c -> c.text(100f, 420f, "Une ligne de texte bien horizontale pour mesurer", 18f, 0xFF000000.toInt()) }
        }
        val dst = File(dir, "turned.pdf").path
        var count = 0
        engine.edit(src, null, dst) { count = it.rotateContent(listOf(0), 4f) }
        assertEquals(1, count)
        Loader.loadPDF(File(dst)).use { doc ->
            val image = org.apache.pdfbox.rendering.PDFRenderer(doc).renderImageWithDPI(0, 100f, org.apache.pdfbox.rendering.ImageType.GRAY)
            // L'analyse automatique mesure maintenant une pente d'environ 4 degres.
            assertEquals(4f, kotlin.math.abs(PageTools.skewDegrees(image.toGrayImage())), 1f)
        }
    }
}
