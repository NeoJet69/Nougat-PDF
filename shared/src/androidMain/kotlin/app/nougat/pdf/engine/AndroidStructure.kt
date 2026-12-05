package app.nougat.pdf.engine

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem

/*
 * La structure du document pour le Markdown et l'EPUB : signets, titre et auteur, images des pages
 * (meme code que sur ordinateur, avec PdfBox-Android).
 */

/** Les signets, dans l'ordre (2000 au plus, une boucle dans le fichier ne bloque pas). */
internal fun outlineAndroid(doc: PDDocument): List<OutlineEntry> {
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

internal fun infoAndroid(doc: PDDocument): DocInfo {
    val info = doc.documentInformation
    return DocInfo(info?.title?.trim()?.takeIf { it.isNotEmpty() }, info?.author?.trim()?.takeIf { it.isNotEmpty() })
}

/** Les images posees par la page [index], la ou on les voit. */
internal fun imageRectsAndroid(doc: PDDocument, index: Int): List<NormRect> {
    val page = doc.getPage(index)
    val box = page.cropBox
    val geometry = PageGeometry(box.lowerLeftX, box.lowerLeftY, box.width, box.height, normalizeRotation(page.rotation))
    val finder = PageImageFinder()
    finder.processPage(page)
    return finder.found.map { (_, ctm) -> geometry.imageRect(ctm) }
}
