package app.nougat.pdf.engine

import kotlinx.coroutines.test.runTest
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import java.awt.image.BufferedImage
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DesktopStructureTest {
    @Test
    fun outline_info_and_images_are_read() = runTest {
        val file = createTempDirectory("nougat-structure").toFile().resolve("doc.pdf")
        PDDocument().use { doc ->
            val first = PDPage(PDRectangle(600f, 800f))
            val second = PDPage(PDRectangle(600f, 800f))
            doc.addPage(first)
            doc.addPage(second)
            val picture = LosslessFactory.createFromImage(doc, BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB))
            PDPageContentStream(doc, second).use { it.drawImage(picture, 100f, 500f, 300f, 200f) }
            val outline = PDDocumentOutline()
            val chapter = PDOutlineItem().apply { title = "Chapitre 1"; setDestination(first) }
            chapter.addLast(PDOutlineItem().apply { title = "Section 1.1"; setDestination(second) })
            outline.addLast(chapter)
            doc.documentCatalog.documentOutline = outline
            doc.documentInformation.title = "Mon livre"
            doc.documentInformation.author = "Ada"
            doc.save(file)
        }
        DesktopPdfEngine().open(file.path).use { doc ->
            assertEquals(listOf(OutlineEntry("Chapitre 1", 0, 0), OutlineEntry("Section 1.1", 1, 1)), doc.outline())
            assertEquals(DocInfo("Mon livre", "Ada"), doc.info())
            val rects = doc.imageRects(1)
            assertEquals(1, rects.size)
            val r = rects.single()
            assertTrue(kotlin.math.abs(r.left - 100f / 600f) < 1e-3f && kotlin.math.abs(r.top - 100f / 800f) < 1e-3f, r.toString())
            assertNotNull(doc.renderZoneJpeg(1, r, 72))
        }
    }
}
