package app.nougat.pdf.engine

/*
 * Deplacer, redimensionner, dupliquer une annotation deja posee (avant qu'elle soit gravee) :
 * trait, texte, rectangle « Masquer », signature. Tout est en fractions de la page.
 */
object MarkEditing {
    /** [mark] deplacee de [dx], [dy], sans sortir de la page. */
    fun moved(mark: Mark, dx: Float, dy: Float): Mark {
        val b = mark.bounds()
        val ddx = dx.coerceIn(-b.left, 1f - b.right)
        val ddy = dy.coerceIn(-b.top, 1f - b.bottom)
        return when (mark) {
            is InkMark -> mark.copy(points = mark.points.map { NPoint(it.x + ddx, it.y + ddy) })
            is TextMark -> mark.copy(x = mark.x + ddx, y = mark.y + ddy)
            is BoxMark -> mark.copy(rect = shift(mark.rect, ddx, ddy))
            is SignatureMark -> mark.copy(rect = shift(mark.rect, ddx, ddy))
        }
    }

    /** [mark] mise dans le cadre [target] (meme coin haut gauche ou non) ; le texte change de taille. */
    fun resized(mark: Mark, target: NormRect): Mark {
        val b = mark.bounds()
        val t = NormRect(
            target.left.coerceIn(0f, 1f), target.top.coerceIn(0f, 1f),
            target.right.coerceIn(0f, 1f).coerceAtLeast(target.left + MIN), target.bottom.coerceIn(0f, 1f).coerceAtLeast(target.top + MIN),
        )
        val sx = if (b.right > b.left) (t.right - t.left) / (b.right - b.left) else 1f
        val sy = if (b.bottom > b.top) (t.bottom - t.top) / (b.bottom - b.top) else 1f
        return when (mark) {
            is InkMark -> mark.copy(points = mark.points.map { NPoint(t.left + (it.x - b.left) * sx, t.top + (it.y - b.top) * sy) })
            // Le texte garde ses proportions : la hauteur decide de la taille des lettres.
            is TextMark -> mark.copy(x = t.left, y = t.top, size = (mark.size * sy).coerceIn(4f, 200f))
            is BoxMark -> mark.copy(rect = t)
            is SignatureMark -> mark.copy(rect = t)
        }
    }

    /** Une copie de [mark] posee sur la page [page], coin haut gauche en [at]. */
    fun placed(mark: Mark, page: Int, at: NPoint): Mark {
        val b = mark.bounds()
        val onPage = when (mark) {
            is InkMark -> mark.copy(page = page)
            is TextMark -> mark.copy(page = page)
            is BoxMark -> mark.copy(page = page)
            is SignatureMark -> mark.copy(page = page)
        }
        return moved(onPage, at.x - b.left, at.y - b.top)
    }

    /** Copie decalee un peu en bas a droite (« Dupliquer »). */
    fun duplicated(mark: Mark): Mark {
        val b = mark.bounds()
        return placed(mark, mark.page, NPoint(b.left + OFFSET, b.top + OFFSET))
    }

    private fun shift(r: NormRect, dx: Float, dy: Float) = NormRect(r.left + dx, r.top + dy, r.right + dx, r.bottom + dy)

    private const val MIN = 0.01f
    private const val OFFSET = 0.025f
}
