package app.nougat.pdf.engine

import kotlin.math.abs

/*
 * Images et figures pour le Markdown et l'EPUB (idee reprise de PDF Craft) : chaque image de la page
 * garde sa place dans le texte, avec sa legende (« Figure 2. ... », « Tableau 1 : ... ») si elle en a
 * une juste au-dessous ou au-dessus. Le texte ecrit dans une figure (ses etiquettes) part avec elle.
 */

/** Une image de la page : sa place et le nom de son fichier (« images/page3-1.jpg »). */
class PageImage(val rect: NormRect, val name: String)

internal object Figures {
    private val CAPTION = Regex(
        "^(fig(ure|ura)?|abb(ildung)?|tab(le|leau|elle|la|ella)?|illustration|image|photo|graphique|sch[ée]ma|plan|afbeelding|rysunek|bild|diagram(me)?)\\.?\\s*[\\dIVXivx]",
        RegexOption.IGNORE_CASE,
    )

    /** Une figure prete : l'image, sa legende (ou null) et les lignes qu'elle emporte. */
    class Figure(val image: PageImage, val caption: String?, val taken: Set<TextBlock>)

    /** Garde une image si elle n'est ni minuscule (puce, filet) ni la page entiere (scan). */
    fun worthKeeping(r: NormRect): Boolean {
        val w = r.right - r.left
        val h = r.bottom - r.top
        return w >= 0.04f && h >= 0.03f && w * h >= 0.008f && w * h <= 0.85f
    }

    /**
     * Les figures de la page. Une image couverte de beaucoup de texte est un fond (cadre decoratif,
     * papier a en-tete) : elle est laissee de cote et son texte reste dans le flux.
     */
    fun of(images: List<PageImage>, blocks: List<TextBlock>, w: Float, h: Float): List<Figure> {
        val out = ArrayList<Figure>()
        val used = HashSet<TextBlock>()
        for (img in images) {
            val r = img.rect
            val area = (r.right - r.left) * (r.bottom - r.top)
            val inside = blocks.filter { b -> b !in used && contains(r, (b.rect.left + b.rect.right) / 2, (b.rect.top + b.rect.bottom) / 2) }
            val covered = inside.sumOf { ((it.rect.right - it.rect.left) * (it.rect.bottom - it.rect.top)).toDouble() }
            if (covered > area * 0.15f || inside.sumOf { it.text.length } > 300) continue
            val taken = inside.toMutableSet()
            val caption = caption(r, blocks.filter { it !in used && it !in taken }, h)
            taken.addAll(caption)
            used.addAll(taken)
            out.add(Figure(img, caption.takeIf { it.isNotEmpty() }?.joinToString(" ") { Formulas.inline(it.text).trim() }, taken))
        }
        return out
    }

    /** La legende : une ligne « Figure ... » juste dessous (ou dessus), et ses lignes suivantes. */
    private fun caption(r: NormRect, blocks: List<TextBlock>, h: Float): List<TextBlock> {
        fun overlapsX(b: TextBlock) = b.rect.left < r.right && b.rect.right > r.left
        val near = blocks.filter { b ->
            val lh = (b.rect.bottom - b.rect.top).coerceAtLeast(2f / h)
            overlapsX(b) && CAPTION.containsMatchIn(Formulas.inline(b.text).trim()) &&
                ((b.rect.top >= r.bottom - lh * 0.5f && b.rect.top - r.bottom <= lh * 3f) || (b.rect.bottom <= r.top + lh * 0.5f && r.top - b.rect.bottom <= lh * 3f))
        }.minByOrNull { b -> minOf(abs(b.rect.top - r.bottom), abs(r.top - b.rect.bottom)) } ?: return emptyList()
        val lines = arrayListOf(near)
        // Les lignes suivantes de la legende : meme taille, juste dessous, deux de plus au plus.
        repeat(2) {
            val last = lines.last()
            val lh = last.rect.bottom - last.rect.top
            val next = blocks.filter { b ->
                b !in lines && overlapsX(b) && abs(b.fontSize - near.fontSize) < 0.6f &&
                    b.rect.top >= last.rect.bottom - lh * 0.3f && b.rect.top - last.rect.bottom <= lh * 0.8f
            }.minByOrNull { it.rect.top } ?: return lines
            lines.add(next)
        }
        return lines
    }

    private fun contains(r: NormRect, x: Float, y: Float) = x >= r.left && x <= r.right && y >= r.top && y <= r.bottom

    /** Le Markdown d'une figure : l'image, puis la legende en italique. */
    fun markdown(f: Figure): String {
        val caption = f.caption
        val alt = caption.orEmpty().replace("[", "(").replace("]", ")")
        return if (caption == null) "![](${f.image.name})" else "![$alt](${f.image.name})\n*${caption.replace("*", "\\*")}*"
    }

    /** Les images posees au meme endroit sur la plupart des pages (logo, en-tete) : a laisser de cote. */
    fun repeated(pages: List<List<PageImage>>): Set<String> {
        if (pages.size < 3) return emptySet()
        val all = pages.flatMapIndexed { p, list -> list.map { p to it } }
        val out = HashSet<String>()
        for ((page, img) in all) {
            val same = all.filter { (p, o) -> p != page && close(o.rect, img.rect) }.map { it.first }.toSet()
            if (same.size + 1 >= 3 && (same.size + 1) * 2 >= pages.size) out.add(img.name)
        }
        return out
    }

    private fun close(a: NormRect, b: NormRect) =
        abs(a.left - b.left) < 0.01f && abs(a.top - b.top) < 0.01f && abs(a.right - b.right) < 0.01f && abs(a.bottom - b.bottom) < 0.01f
}
