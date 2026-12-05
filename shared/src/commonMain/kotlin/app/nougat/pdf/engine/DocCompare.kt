package app.nougat.pdf.engine

/*
 * Comparer deux versions d'un document (un devis, un contrat...) : les lignes de texte des deux
 * fichiers sont alignees (plus longue suite commune), puis chaque passage modifie est compare mot a
 * mot. Le resultat devient un rapport en Markdown, puis un PDF.
 */

/** Une ligne de texte et sa page (a partir de 0). */
data class CompareLine(val page: Int, val text: String)

/** Un passage different : lignes retirees de l'ancienne version, ajoutees dans la nouvelle. */
data class CompareChange(val removed: List<CompareLine>, val added: List<CompareLine>) {
    val kind: Kind get() = when {
        removed.isEmpty() -> Kind.Added
        added.isEmpty() -> Kind.Removed
        else -> Kind.Changed
    }

    enum class Kind { Added, Removed, Changed }
}

/** Les mots d'une ligne, chacun marque « change » ou non. */
data class CompareWord(val text: String, val changed: Boolean)

object DocCompare {
    /** Au-dela, les deux textes sont trop differents pour un alignement fin (memoire). */
    private const val MAX_EDITS = 2000

    /** Les lignes de chaque page, espaces normalises, lignes vides retirees. */
    fun lines(pages: List<List<TextBlock>>): List<CompareLine> =
        pages.flatMapIndexed { page, blocks ->
            blocks.sortedWith(compareBy({ it.rect.top }, { it.rect.left }))
                .map { CompareLine(page, normalize(it.text)) }
                .filter { it.text.isNotEmpty() }
        }

    fun normalize(text: String): String = text.replace(Regex("\\s+"), " ").trim()

    /** Les passages qui different entre [old] et [new], dans l'ordre du document. */
    fun changes(old: List<CompareLine>, new: List<CompareLine>): List<CompareChange> {
        val ops = diff(old.map { it.text }, new.map { it.text })
        val out = ArrayList<CompareChange>()
        var removed = ArrayList<CompareLine>()
        var added = ArrayList<CompareLine>()
        var i = 0
        var j = 0
        fun flush() {
            if (removed.isNotEmpty() || added.isNotEmpty()) out.add(CompareChange(removed, added))
            removed = ArrayList()
            added = ArrayList()
        }
        for (op in ops) {
            when (op) {
                Op.Same -> { flush(); i++; j++ }
                Op.Remove -> removed.add(old[i++])
                Op.Add -> added.add(new[j++])
            }
        }
        flush()
        return out
    }

    /** Les mots de [old] et de [new], ceux qui different marques. */
    fun words(old: String, new: String): Pair<List<CompareWord>, List<CompareWord>> {
        val a = old.split(' ').filter { it.isNotEmpty() }
        val b = new.split(' ').filter { it.isNotEmpty() }
        val ops = diff(a, b)
        val left = ArrayList<CompareWord>()
        val right = ArrayList<CompareWord>()
        var i = 0
        var j = 0
        for (op in ops) {
            when (op) {
                Op.Same -> { left.add(CompareWord(a[i++], false)); right.add(CompareWord(b[j++], false)) }
                Op.Remove -> left.add(CompareWord(a[i++], true))
                Op.Add -> right.add(CompareWord(b[j++], true))
            }
        }
        return left to right
    }

    internal enum class Op { Same, Remove, Add }

    /**
     * Alignement de Myers (le moins de retraits et d'ajouts possible). Debut et fin communs sont
     * retires d'abord. Trop de differences : tout est retire puis tout est ajoute.
     */
    internal fun <T> diff(a: List<T>, b: List<T>): List<Op> {
        var start = 0
        while (start < a.size && start < b.size && a[start] == b[start]) start++
        var endA = a.size
        var endB = b.size
        while (endA > start && endB > start && a[endA - 1] == b[endB - 1]) { endA--; endB-- }
        val middle = myers(a.subList(start, endA), b.subList(start, endB))
        return List(start) { Op.Same } + middle + List(a.size - endA) { Op.Same }
    }

    private fun <T> myers(a: List<T>, b: List<T>): List<Op> {
        val n = a.size
        val m = b.size
        if (n == 0) return List(m) { Op.Add }
        if (m == 0) return List(n) { Op.Remove }
        val maxD = minOf(n + m, MAX_EDITS)
        val offset = maxD + 1
        var v = IntArray(2 * maxD + 3)
        val trace = ArrayList<IntArray>()
        var found = -1
        loop@ for (d in 0..maxD) {
            // Seule la plage -d..d sert au retour en arriere : on ne garde qu'elle.
            trace.add(v.copyOfRange(offset - d, offset + d + 1))
            val next = v.copyOf()
            var k = -d
            while (k <= d) {
                var x = if (k == -d || (k != d && v[offset + k - 1] < v[offset + k + 1])) v[offset + k + 1] else v[offset + k - 1] + 1
                var y = x - k
                while (x < n && y < m && a[x] == b[y]) { x++; y++ }
                next[offset + k] = x
                if (x >= n && y >= m) {
                    v = next
                    found = d
                    break@loop
                }
                k += 2
            }
            v = next
        }
        if (found < 0) return List(n) { Op.Remove } + List(m) { Op.Add }
        // Retour en arriere sur les tableaux gardes a chaque etape.
        val ops = ArrayList<Op>()
        var x = n
        var y = m
        for (d in found downTo 1) {
            val prev = trace[d]
            val k = x - y
            val down = k == -d || (k != d && prev[k - 1 + d] < prev[k + 1 + d])
            val prevK = if (down) k + 1 else k - 1
            val prevX = prev[prevK + d]
            val prevY = prevX - prevK
            while (x > prevX && y > prevY) { ops.add(Op.Same); x--; y-- }
            if (down) { ops.add(Op.Add); y-- } else { ops.add(Op.Remove); x-- }
        }
        while (x > 0 && y > 0) { ops.add(Op.Same); x--; y-- }
        ops.reverse()
        return ops
    }

    /** Textes du rapport, dans la langue de l'appli. */
    class Labels(
        val title: String,
        val subtitle: String,
        val summary: String,
        val identical: String,
        val page: String,
        val added: String,
        val removed: String,
        val before: String,
        val after: String,
    )

    /**
     * Le rapport : titre, resume, puis chaque passage avec sa page. Les mots changes sont en gras.
     * [Labels.page] contient {0} (numero de page), [Labels.summary] contient {0}, {1} et {2}
     * (passages modifies, ajoutes, retires).
     */
    fun markdown(changes: List<CompareChange>, labels: Labels): String = buildString {
        append("# ").append(labels.title).append("\n\n")
        append("*").append(escape(labels.subtitle)).append("*\n\n")
        if (changes.isEmpty()) {
            append(labels.identical).append("\n")
            return@buildString
        }
        val counts = changes.groupingBy { it.kind }.eachCount()
        append(
            labels.summary
                .replace("{0}", (counts[CompareChange.Kind.Changed] ?: 0).toString())
                .replace("{1}", (counts[CompareChange.Kind.Added] ?: 0).toString())
                .replace("{2}", (counts[CompareChange.Kind.Removed] ?: 0).toString()),
        ).append("\n\n")
        for (c in changes) {
            val page = (c.added.firstOrNull() ?: c.removed.first()).page + 1
            append("### ").append(labels.page.replace("{0}", page.toString())).append("\n\n")
            when (c.kind) {
                CompareChange.Kind.Added -> c.added.forEach { append("- ").append(labels.added).append(" **").append(escape(it.text)).append("**\n") }
                CompareChange.Kind.Removed -> c.removed.forEach { append("- ").append(labels.removed).append(" ").append(escape(it.text)).append("\n") }
                CompareChange.Kind.Changed -> {
                    val (left, right) = words(c.removed.joinToString(" ") { it.text }, c.added.joinToString(" ") { it.text })
                    append("- ").append(labels.before).append(" ").append(styled(left)).append("\n")
                    append("- ").append(labels.after).append(" ").append(styled(right)).append("\n")
                }
            }
            append("\n")
        }
    }.trimEnd() + "\n"

    /** Les mots changes qui se suivent sont mis en gras ensemble. */
    private fun styled(words: List<CompareWord>): String = buildString {
        var i = 0
        while (i < words.size) {
            if (isNotEmpty()) append(' ')
            if (words[i].changed) {
                var j = i
                while (j < words.size && words[j].changed) j++
                append("**").append(escape(words.subList(i, j).joinToString(" ") { it.text })).append("**")
                i = j
            } else {
                append(escape(words[i].text))
                i++
            }
        }
    }

    private fun escape(s: String): String = buildString {
        for (c in s) {
            if (c == '\\' || c == '*' || c == '_' || c == '`' || c == '[') append('\\')
            append(c)
        }
    }
}
