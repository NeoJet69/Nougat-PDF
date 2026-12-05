package app.nougat.pdf.engine

import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * OCR d'une zone : l'utilisateur tire un cadre sur la page. Si la page a du vrai texte (ou un texte
 * deja reconnu) dans le cadre, on le prend tel quel ; sinon on reconnait l'image coupee au cadre.
 */
object ZoneText {
    /** Le texte des lignes [blocks] dont le centre est dans [zone], ligne par ligne, de haut en bas. */
    fun fromBlocks(blocks: List<TextBlock>, zone: NormRect): String {
        val inside = blocks.filter { b ->
            val cx = (b.rect.left + b.rect.right) / 2
            val cy = (b.rect.top + b.rect.bottom) / 2
            cx in zone.left..zone.right && cy in zone.top..zone.bottom && b.text.isNotBlank()
        }
        val rows = ArrayList<MutableList<TextBlock>>()
        for (b in inside.sortedBy { it.rect.bottom }) {
            val row = rows.lastOrNull()
            val h = (b.rect.bottom - b.rect.top).coerceAtLeast(0.001f)
            if (row != null && abs(row.first().rect.bottom - b.rect.bottom) <= h * 0.4f) row.add(b) else rows.add(mutableListOf(b))
        }
        return rows.joinToString("\n") { r -> r.sortedBy { it.rect.left }.joinToString(" ") { it.text.trim() } }.trim()
    }

    /** Les lignes [blocks] dans l'ordre de lecture : rangees de haut en bas, puis de gauche a droite. */
    fun readingOrder(blocks: List<TextBlock>): List<TextBlock> {
        val rows = ArrayList<MutableList<TextBlock>>()
        for (b in blocks.filter { it.text.isNotBlank() }.sortedBy { it.rect.bottom }) {
            val row = rows.lastOrNull()
            val h = (b.rect.bottom - b.rect.top).coerceAtLeast(0.001f)
            if (row != null && abs(row.first().rect.bottom - b.rect.bottom) <= h * 0.4f) row.add(b) else rows.add(mutableListOf(b))
        }
        return rows.flatMap { r -> r.sortedBy { it.rect.left } }
    }

    /**
     * Selection de texte en mode Lire : les lignes entre le point de depart et le point d'arrivee
     * (fractions de la page), dans l'ordre de lecture, comme une selection dans un traitement de texte.
     */
    fun selectBetween(blocks: List<TextBlock>, fromX: Float, fromY: Float, toX: Float, toY: Float): List<TextBlock> {
        val ordered = readingOrder(blocks)
        if (ordered.isEmpty()) return emptyList()
        fun nearest(x: Float, y: Float): Int = ordered.indices.minBy { i ->
            val r = ordered[i].rect
            val dx = if (x < r.left) r.left - x else if (x > r.right) x - r.right else 0f
            val dy = if (y < r.top) r.top - y else if (y > r.bottom) y - r.bottom else 0f
            // Une ligne voisine en hauteur compte plus qu'une ligne voisine en largeur.
            dx * 0.3f + dy * 3f
        }
        val a = nearest(fromX, fromY)
        val b = nearest(toX, toY)
        return ordered.subList(minOf(a, b), maxOf(a, b) + 1)
    }

    /** Le texte des lignes choisies, une rangee par ligne. */
    fun joined(selected: List<TextBlock>): String {
        if (selected.isEmpty()) return ""
        val zone = NormRect(-1f, -1f, 2f, 2f)
        return fromBlocks(selected, zone)
    }

    /** Largeur de rendu (pixels) pour lire une page de [widthPts] points a environ 300 dpi. */
    fun renderWidth(widthPts: Float): Int = (widthPts / 72f * 300f).roundToInt().coerceIn(600, 4200)

    /**
     * Les pixels gris (un octet par point) de la partie [zone] de l'image [page], avec une marge
     * blanche autour (Tesseract lit mieux un texte qui ne touche pas le bord).
     */
    fun crop(page: ImageBitmap, zone: NormRect): Triple<Int, Int, ByteArray>? {
        val x0 = (zone.left * page.width).roundToInt().coerceIn(0, page.width - 1)
        val y0 = (zone.top * page.height).roundToInt().coerceIn(0, page.height - 1)
        val x1 = (zone.right * page.width).roundToInt().coerceIn(x0 + 1, page.width)
        val y1 = (zone.bottom * page.height).roundToInt().coerceIn(y0 + 1, page.height)
        val w = x1 - x0
        val h = y1 - y0
        if (w < 8 || h < 8) return null
        val argb = IntArray(w * h)
        page.readPixels(argb, startX = x0, startY = y0, width = w, height = h)
        val pad = 16
        val pw = w + 2 * pad
        val ph = h + 2 * pad
        val gray = ByteArray(pw * ph) { 255.toByte() }
        for (y in 0 until h) for (x in 0 until w) {
            val c = argb[y * w + x]
            val a = (c ushr 24) and 0xFF
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            // Transparent = papier blanc.
            val lum = (r * 299 + g * 587 + b * 114) / 1000
            val v = (lum * a + 255 * (255 - a)) / 255
            gray[(y + pad) * pw + x + pad] = v.toByte()
        }
        return Triple(pw, ph, gray)
    }
}
