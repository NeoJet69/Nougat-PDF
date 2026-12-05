package app.nougat.pdf.engine

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer

/*
 * La structure du document pour le Markdown et l'EPUB : signets, titre et auteur, images des pages.
 */

/** Les signets, dans l'ordre (2000 au plus, une boucle dans le fichier ne bloque pas). */
internal fun outlineWithPdfBox(doc: PDDocument): List<OutlineEntry> {
    val root = doc.documentCatalog.documentOutline ?: return emptyList()
    val out = ArrayList<OutlineEntry>()
    val seen = HashSet<Any>()
    fun walk(first: PDOutlineItem?, level: Int) {
        var item = first
        while (item != null && out.size < 2000 && seen.add(item.cosObject)) {
            val page = runCatching { item.findDestinationPage(doc) }.getOrNull()?.let { doc.pages.indexOf(it) } ?: -1
            val title = item.title?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            if (title.isNotEmpty() && page >= 0) out.add(OutlineEntry(title, page, level))
            if (level < 8) walk(item.firstChild, level + 1)
            item = item.nextSibling
        }
    }
    walk(root.firstChild, 0)
    return out
}

internal fun infoWithPdfBox(doc: PDDocument): DocInfo {
    val info = doc.documentInformation
    return DocInfo(info?.title?.trim()?.takeIf { it.isNotEmpty() }, info?.author?.trim()?.takeIf { it.isNotEmpty() })
}

/** Les images posees par la page [index], la ou on les voit. */
internal fun imageRectsWithPdfBox(doc: PDDocument, index: Int): List<NormRect> {
    val page = doc.getPage(index)
    val box = page.cropBox
    val geometry = PageGeometry(box.lowerLeftX, box.lowerLeftY, box.width, box.height, normalizeRotation(page.rotation))
    val finder = PageImageFinder()
    finder.processPage(page)
    return finder.found.map { (_, ctm) -> geometry.imageRect(ctm) }
}

internal fun renderZoneJpegWithPdfBox(renderer: PDFRenderer, index: Int, zone: NormRect, dpi: Int): ByteArray? {
    val image = renderer.renderImageWithDPI(index, dpi.toFloat(), ImageType.RGB)
    val x = (zone.left * image.width).toInt().coerceIn(0, image.width - 1)
    val y = (zone.top * image.height).toInt().coerceIn(0, image.height - 1)
    val w = ((zone.right - zone.left) * image.width).toInt().coerceIn(1, image.width - x)
    val h = ((zone.bottom - zone.top) * image.height).toInt().coerceIn(1, image.height - y)
    if (w < 8 || h < 8) return null
    val out = java.io.ByteArrayOutputStream()
    javax.imageio.ImageIO.write(image.getSubimage(x, y, w, h), "jpg", out)
    return out.toByteArray()
}
