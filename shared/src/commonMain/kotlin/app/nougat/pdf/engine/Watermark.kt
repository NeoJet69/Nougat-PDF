package app.nougat.pdf.engine

import kotlin.math.atan2
import kotlin.math.sqrt

/*
 * Filigrane : un texte (« CONFIDENTIEL », « COPIE »), une image (logo JPEG ou PNG) ou la page d'un
 * autre PDF (papier a en-tete), pose en transparence sur les pages choisies. La mise en place est
 * calculee ici une seule fois ; chaque plateforme ne fait que dessiner (voir [PageCanvas]).
 */

enum class WatermarkPosition { Diagonal, Center, Top, Bottom, TopLeft, TopRight, BottomLeft, BottomRight, Tiled }

enum class WatermarkKind { Text, Image, PdfPage }

data class Watermark(
    val kind: WatermarkKind = WatermarkKind.Text,
    val text: String = "",
    /** Fichier de l'image (JPEG, PNG) ou du PDF, selon [kind]. */
    val path: String? = null,
    /** Page du PDF a poser (0 = la premiere). */
    val pdfPage: Int = 0,
    val position: WatermarkPosition = WatermarkPosition.Diagonal,
    /** 0 (invisible) a 1 (opaque). */
    val opacity: Float = 0.25f,
    /** Largeur du filigrane en part de la largeur de la page (diagonale : de la diagonale). */
    val scale: Float = 0.6f,
    val argb: Int = 0xFFC62828.toInt(),
)

/** Un emplacement : centre (points, origine en bas a gauche), taille et angle (degres). */
data class WatermarkFrame(val cx: Float, val cy: Float, val width: Float, val height: Float, val angle: Float)

object WatermarkLayout {
    /**
     * Les emplacements du filigrane sur une page de [pageW] x [pageH] points, pour un contenu de
     * proportions [contentW] x [contentH] (n'importe quelle unite).
     */
    fun frames(position: WatermarkPosition, scale: Float, pageW: Float, pageH: Float, contentW: Float, contentH: Float): List<WatermarkFrame> {
        val ratio = if (contentW > 0f) contentH / contentW else 0.2f
        val s = scale.coerceIn(0.05f, 1.5f)
        val margin = minOf(pageW, pageH) * 0.05f
        fun at(cx: Float, cy: Float, w: Float, angle: Float = 0f) = WatermarkFrame(cx, cy, w, w * ratio, angle)
        val w = pageW * s
        val h = w * ratio
        return when (position) {
            WatermarkPosition.Diagonal -> {
                val diag = sqrt(pageW * pageW + pageH * pageH)
                listOf(at(pageW / 2, pageH / 2, diag * s * 0.8f, atan2(pageH, pageW) * 180f / kotlin.math.PI.toFloat()))
            }
            WatermarkPosition.Center -> listOf(at(pageW / 2, pageH / 2, w))
            WatermarkPosition.Top -> listOf(at(pageW / 2, pageH - margin - h / 2, w))
            WatermarkPosition.Bottom -> listOf(at(pageW / 2, margin + h / 2, w))
            WatermarkPosition.TopLeft -> listOf(at(margin + w / 2, pageH - margin - h / 2, w))
            WatermarkPosition.TopRight -> listOf(at(pageW - margin - w / 2, pageH - margin - h / 2, w))
            WatermarkPosition.BottomLeft -> listOf(at(margin + w / 2, margin + h / 2, w))
            WatermarkPosition.BottomRight -> listOf(at(pageW - margin - w / 2, margin + h / 2, w))
            WatermarkPosition.Tiled -> {
                // Mosaique penchee a 30 degres : une ligne sur deux decalee.
                val tw = (pageW * s * 0.45f).coerceAtLeast(20f)
                val th = tw * ratio
                val stepX = tw * 1.5f
                val stepY = (th * 4f).coerceAtLeast(tw * 0.6f)
                val out = ArrayList<WatermarkFrame>()
                var row = 0
                var y = stepY / 2
                while (y < pageH + stepY / 2) {
                    var x = if (row % 2 == 0) stepX / 2 else stepX
                    while (x < pageW + stepX / 2) {
                        out.add(WatermarkFrame(x, y, tw, th, 30f))
                        x += stepX
                    }
                    y += stepY
                    row++
                }
                out
            }
        }
    }
}

/** Pose le filigrane [mark] sur les pages [pages] (toutes si vide). */
fun EditableDoc.addWatermark(mark: Watermark, pages: List<Int>) {
    val targets = pages.ifEmpty { (0 until pageCount).toList() }.filter { it in 0 until pageCount }
    for (index in targets) {
        val g = geometry(index)
        draw(index) { canvas ->
            val (cw, ch) = when (mark.kind) {
                WatermarkKind.Text -> canvas.styledWidth(mark.text, 100f, FontKind.Bold) to 72f
                WatermarkKind.Image -> canvas.imageSize(mark.path ?: return@draw)?.let { it.first.toFloat() to it.second.toFloat() } ?: return@draw
                WatermarkKind.PdfPage -> canvas.pdfPageSize(mark.path ?: return@draw, mark.pdfPage) ?: return@draw
            }
            for (f in WatermarkLayout.frames(mark.position, mark.scale, g.displayWidth, g.displayHeight, cw, ch)) {
                when (mark.kind) {
                    WatermarkKind.Text -> canvas.rotatedText(f.cx, f.cy, f.angle, mark.text, 100f * f.width / cw, mark.argb, mark.opacity, FontKind.Bold)
                    WatermarkKind.Image -> canvas.image(mark.path!!, f, mark.opacity)
                    WatermarkKind.PdfPage -> canvas.pdfPage(mark.path!!, mark.pdfPage, f, mark.opacity)
                }
            }
        }
    }
}

/** « 1-3, 5, 8- » : les pages choisies (index a partir de 0), ou null si le texte est faux. Vide : toutes. */
object PageRanges {
    fun parse(text: String, pageCount: Int): List<Int>? {
        val t = text.trim()
        if (t.isEmpty()) return emptyList()
        val out = LinkedHashSet<Int>()
        for (part in t.split(',', ';')) {
            val p = part.trim()
            if (p.isEmpty()) continue
            val dash = p.indexOf('-')
            val (a, b) = if (dash < 0) {
                val n = p.toIntOrNull() ?: return null
                n to n
            } else {
                val a = p.substring(0, dash).trim().ifEmpty { "1" }.toIntOrNull() ?: return null
                val b = p.substring(dash + 1).trim().ifEmpty { pageCount.toString() }.toIntOrNull() ?: return null
                a to b
            }
            if (a < 1 || b < a || b > pageCount) return null
            for (n in a..b) out.add(n - 1)
        }
        return out.toList()
    }
}

/** Ce qui est permis a qui ouvre le document protege (Adobe, navigateurs... respectent ces droits). */
data class PdfProtection(
    /** Mot de passe pour ouvrir ; null : le document s'ouvre sans mot de passe (seuls les droits sont limites). */
    val openPassword: String?,
    val allowPrint: Boolean = true,
    val allowCopy: Boolean = true,
    val allowEdit: Boolean = true,
) {
    val restricted: Boolean get() = !allowPrint || !allowCopy || !allowEdit
}
