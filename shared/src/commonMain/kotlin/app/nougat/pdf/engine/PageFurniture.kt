package app.nougat.pdf.engine

/*
 * « Mobilier » des pages (idee reprise de PDF Craft, logiciel libre MIT) : ce qui se repete en haut
 * ou en bas de presque chaque page (titre courant, nom de l'entreprise, numero de page, « Page 3 sur
 * 12 »). Ce n'est pas le texte du document : on le retire de l'export Markdown et EPUB pour que les
 * paragraphes se suivent sans « Page 4 » au milieu d'une phrase.
 */
object PageFurniture {
    /** Part de la hauteur de la page, en haut et en bas, ou l'on cherche le mobilier. */
    private const val BAND = 0.11f
    private val ROMAN = Regex("\\b[ivxlcdm]{1,7}\\b", RegexOption.IGNORE_CASE)
    private val DIGITS = Regex("\\d+")
    private val SPACES = Regex("\\s+")
    private val FOLIO = Regex(
        "^\\s*[-–—(\\[]?\\s*(?:(?:page|p\\.|seite|pagina|página|s\\.)\\s*)?(?:\\d{1,4}|[ivxlcdm]{1,7})(?:\\s*(?:/|sur|of|von|de|di|of)\\s*\\d{1,4})?\\s*[-–—)\\]]?\\s*$",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Les lignes de [pages] qui sont du mobilier. Il faut au moins 3 pages ; une ligne compte si
     * elle est dans la bande du haut ou du bas et que sa forme (chiffres remplaces) revient sur au
     * moins 40 % des pages (au moins 2), a peu pres au meme endroit. Un numero de page seul dans
     * une bande compte toujours des qu'il y a 3 pages.
     */
    fun detect(pages: List<PageLines>): Set<TextBlock> {
        if (pages.size < 3) return emptySet()
        class Candidate(val page: Int, val block: TextBlock, val key: String, val top: Boolean)
        val candidates = ArrayList<Candidate>()
        pages.forEachIndexed { index, page ->
            for (b in page.blocks) {
                val top = b.rect.bottom <= BAND
                val bottom = b.rect.top >= 1f - BAND
                if (!top && !bottom) continue
                val key = shape(b.text)
                if (key.isEmpty()) continue
                candidates.add(Candidate(index, b, key, top))
            }
        }
        val needed = maxOf(2, (pages.size * 0.4f).toInt())
        val result = HashSet<TextBlock>()
        for ((_, group) in candidates.groupBy { it.key to it.top }) {
            val onPages = group.map { it.page }.toSet().size
            val folio = group.all { FOLIO.matches(it.block.text) }
            if (onPages >= needed || (folio && onPages >= 2)) {
                // Meme endroit (a 6 % de la page pres) que la majorite du groupe.
                val ys = group.map { (it.block.rect.top + it.block.rect.bottom) / 2 }.sorted()
                val median = ys[ys.size / 2]
                group.filter { kotlin.math.abs((it.block.rect.top + it.block.rect.bottom) / 2 - median) <= 0.06f }
                    .forEach { result.add(it.block) }
            }
        }
        return result
    }

    /** La forme d'une ligne : minuscules, chiffres et chiffres romains remplaces par « # ». */
    internal fun shape(text: String): String =
        text.trim().lowercase()
            .replace(DIGITS, "#")
            .replace(ROMAN, "#")
            .replace(SPACES, " ")
}
