package app.nougat.pdf.engine

/*
 * Ordre de lecture d'une page compliquee (deux colonnes, encadre sur le cote, titre au-dessus des
 * colonnes) : la page est decoupee le long de ses grands blancs (decoupe « XY » recursive). Une
 * bande horizontale sans colonnes reste d'un seul morceau ; une bande a colonnes est lue colonne par
 * colonne, de gauche a droite. C'est une regle de mise en page, pas une IA : une mise en page
 * vraiment inhabituelle peut encore etre lue dans le desordre.
 */
object ReadingOrder {
    /** Les zones de la page, chacune une liste de lignes, dans l'ordre ou on les lit. */
    fun regions(blocks: List<TextBlock>, pageWidth: Float, pageHeight: Float): List<List<TextBlock>> {
        if (blocks.size < 2) return listOf(blocks)
        val sizes = blocks.map { it.fontSize }.sorted()
        val body = sizes[sizes.size / 2].coerceAtLeast(4f)
        return split(blocks, Metrics(pageWidth, pageHeight, body)).filter { it.isNotEmpty() }
    }

    private class Metrics(val w: Float, val h: Float, val body: Float)

    private fun split(blocks: List<TextBlock>, m: Metrics): List<List<TextBlock>> {
        if (blocks.size < 2) return listOf(blocks)
        columnCut(blocks, m)?.let { (left, right) -> return split(left, m) + split(right, m) }
        val bands = bands(blocks, m)
        if (bands.size < 2) return listOf(blocks)
        // Les bandes sans colonnes qui se suivent sont recollees : un tableau ou une liste reste entier.
        val out = ArrayList<List<TextBlock>>()
        val flat = ArrayList<TextBlock>()
        for (band in bands) {
            val sub = split(band, m)
            if (sub.size == 1) {
                flat.addAll(band)
            } else {
                if (flat.isNotEmpty()) out.add(flat.toList()).also { flat.clear() }
                out.addAll(sub)
            }
        }
        if (flat.isNotEmpty()) out.add(flat.toList())
        return out
    }

    /** Les bandes horizontales separees par un blanc d'au moins une demi-ligne sur toute la largeur. */
    private fun bands(blocks: List<TextBlock>, m: Metrics): List<List<TextBlock>> {
        val sorted = blocks.sortedBy { it.rect.top }
        val minGap = m.body * 0.6f / m.h
        val out = ArrayList<MutableList<TextBlock>>()
        var bottom = Float.NEGATIVE_INFINITY
        for (b in sorted) {
            if (out.isEmpty() || b.rect.top - bottom > minGap) out.add(mutableListOf(b)) else out.last().add(b)
            bottom = maxOf(bottom, b.rect.bottom)
        }
        return out
    }

    /**
     * Une separation verticale nette (gouttiere) entre deux colonnes de texte, ou null. Chaque cote
     * doit ressembler a du texte suivi (lignes assez longues) : les colonnes d'un tableau (montants,
     * libelles courts) ne sont pas coupees.
     */
    private fun columnCut(blocks: List<TextBlock>, m: Metrics): Pair<List<TextBlock>, List<TextBlock>>? {
        val minGap = maxOf(m.body * 1.4f, 8f) / m.w
        val spans = blocks.sortedBy { it.rect.left }
        var reach = spans.first().rect.right
        var best: Pair<Float, Float>? = null
        for (b in spans.drop(1)) {
            val gap = b.rect.left - reach
            if (gap >= minGap && (best == null || gap > best.second - best.first)) best = reach to b.rect.left
            reach = maxOf(reach, b.rect.right)
        }
        val (from, to) = best ?: return null
        val left = blocks.filter { it.rect.right <= from + 1e-4f }
        val right = blocks.filter { it.rect.left >= to - 1e-4f }
        if (left.isEmpty() || right.isEmpty() || left.size + right.size != blocks.size) return null
        return if (looksLikeText(left, m) && looksLikeText(right, m)) left to right else null
    }

    private fun looksLikeText(side: List<TextBlock>, m: Metrics): Boolean {
        val chars = side.sumOf { it.text.trim().length }
        val width = (side.maxOf { it.rect.right } - side.minOf { it.rect.left }) * m.w
        // Au moins 15 % de la page, des lignes de 15 caracteres en moyenne, et de quoi lire.
        return width >= m.w * 0.15f && chars >= 40 && chars.toFloat() / side.size >= 15f
    }
}
