package app.nougat.pdf.engine

import kotlin.math.abs

/*
 * Exposants, indices et notes de bas de page pour le Markdown et l'EPUB (idees reprises de PDF
 * Craft). Un exposant est un petit morceau de texte colle a droite d'un plus grand et un peu plus
 * haut ; une note de bas de page est une ligne en petit, en bas de page, qui commence par le meme
 * numero qu'un exposant (ou un chiffre colle a un mot) du texte de la page.
 */

/** Exposants et indices : reperes dans les lignes, gardes entre deux marques jusqu'a l'ecriture. */
internal object Scripts {
    const val SUP_OPEN = ''
    const val SUP_CLOSE = ''
    const val SUB_OPEN = ''
    const val SUB_CLOSE = ''

    /** Colle chaque petit morceau en exposant ou en indice au morceau qui le precede. */
    fun attach(blocks: List<TextBlock>, w: Float, h: Float): List<TextBlock> {
        val out = blocks.toMutableList()
        for (s in blocks.filter { it.text.length <= 12 }) {
            val sIndex = out.indexOf(s)
            if (sIndex < 0) continue
            val base = out.filter { b ->
                b !== s && b.fontSize >= s.fontSize * 1.18f && b.scanned == s.scanned &&
                    (s.rect.left - b.rect.right) * w in (-0.3f * b.fontSize)..(0.6f * b.fontSize) &&
                    s.rect.bottom > b.rect.top && s.rect.top < b.rect.bottom
            }.minByOrNull { abs(s.rect.left - it.rect.right) } ?: continue
            val baseHeight = base.rect.bottom - base.rect.top
            val raised = base.rect.bottom - s.rect.bottom
            val (open, close) = when {
                raised > baseHeight * 0.18f -> SUP_OPEN to SUP_CLOSE
                -raised > baseHeight * 0.08f -> SUB_OPEN to SUB_CLOSE
                else -> continue
            }
            val baseIndex = out.indexOf(base)
            out[baseIndex] = base.copy(
                text = base.text + open + s.text.trim() + close,
                rect = NormRect(base.rect.left, base.rect.top, maxOf(base.rect.right, s.rect.right), base.rect.bottom),
            )
            out.remove(s)
        }
        return out
    }

    private const val SUP_FROM = "0123456789+-=()niaebcdfghjklmoprstuvwxyz"
    private const val SUP_TO = "⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁼⁽⁾ⁿⁱᵃᵉᵇᶜᵈᶠᵍʰʲᵏˡᵐᵒᵖʳˢᵗᵘᵛʷˣʸᶻ"
    private const val SUB_FROM = "0123456789+-=()aeoxhklmnpstijruv"
    private const val SUB_TO = "₀₁₂₃₄₅₆₇₈₉₊₋₌₍₎ₐₑₒₓₕₖₗₘₙₚₛₜᵢⱼᵣᵤᵥ"

    /** Le texte lisible : exposants et indices en caracteres Unicode quand ils existent (m², CO₂). */
    fun plain(text: String): String {
        if (text.none { it in SUP_OPEN..SUB_CLOSE }) return text
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == SUP_OPEN || c == SUB_OPEN) {
                val close = if (c == SUP_OPEN) SUP_CLOSE else SUB_CLOSE
                val end = text.indexOf(close, i + 1).let { if (it < 0) text.length else it }
                val inner = text.substring(i + 1, end)
                val (from, to) = if (c == SUP_OPEN) SUP_FROM to SUP_TO else SUB_FROM to SUB_TO
                sb.append(if (inner.all { it in from }) inner.map { to[from.indexOf(it)] }.joinToString("") else inner)
                i = end + 1
            } else {
                if (c !in SUP_OPEN..SUB_CLOSE) sb.append(c)
                i++
            }
        }
        return sb.toString()
    }
}

/** Les notes de bas de page d'une page : retirees du texte, et leurs appels remplaces par [^n]. */
internal object Footnotes {
    class Note(val id: Int, val text: String)

    private const val SUPERSCRIPT_DIGITS = "⁰¹²³⁴⁵⁶⁷⁸⁹"
    private val DEFINITION = Regex("^([⁰¹²³⁴⁵⁶⁷⁸⁹]{1,3}|\\d{1,3})[.)]?\\s*(\\S.*)$")
    private val LABEL_ONLY = Regex("^\\s*(?:[⁰¹²³⁴⁵⁶⁷⁸⁹]{1,3}|\\d{1,3})\\s*$")

    /** « ² » ou « 2 » -> « 2 ». */
    private fun label(raw: String) = raw.map { c -> SUPERSCRIPT_DIGITS.indexOf(c).let { if (it >= 0) '0' + it else c } }.joinToString("").trim()

    /**
     * Les lignes de la page sans les notes (appels remplaces par [^id]), et les notes trouvees,
     * numerotees a partir de [firstId]. Une note dont l'appel n'est pas trouve reste dans le texte.
     */
    fun extract(blocks: List<TextBlock>, body: Float, w: Float, firstId: Int): Pair<List<TextBlock>, List<Note>> {
        val small = blocks.filter { it.fontSize <= body * 0.92f && it.rect.top >= 0.5f }
            .sortedWith(compareBy({ it.rect.top }, { it.rect.left }))
        if (small.isEmpty()) return blocks to emptyList()
        // 1. Le debut de chaque note : un numero, colle au texte ou a part juste a gauche.
        class Start(val label: String, val first: TextBlock, val text: String, val used: Set<TextBlock>)
        val starts = ArrayList<Start>()
        val taken = HashSet<TextBlock>()
        for (b in small) {
            if (b in taken) continue
            val raw = Formulas.inline(b.text).trim()
            if (LABEL_ONLY.matches(raw)) {
                val next = small.filter { n ->
                    n !== b && n !in taken && n.rect.left >= b.rect.left && (n.rect.left - b.rect.right) * w < b.fontSize * 2f &&
                        n.rect.top < b.rect.bottom && n.rect.bottom > b.rect.top
                }.minByOrNull { it.rect.left } ?: continue
                starts.add(Start(label(raw), b, Formulas.inline(next.text).trim(), setOf(b, next)))
                taken.add(b)
                taken.add(next)
            } else {
                val m = DEFINITION.find(raw) ?: continue
                if (raw.length < 4) continue
                starts.add(Start(label(m.groupValues[1]), b, m.groupValues[2], setOf(b)))
                taken.add(b)
            }
        }
        if (starts.isEmpty()) return blocks to emptyList()
        // 2. Les lignes suivantes (en petit, plus bas) continuent la note du dessus.
        val zoneTop = starts.minOf { it.first.rect.top }
        val zone = small.filter { it.rect.top >= zoneTop - 1e-4f }
        val texts = LinkedHashMap<Start, StringBuilder>()
        val members = HashMap<Start, MutableSet<TextBlock>>()
        var current: Start? = null
        for (b in zone) {
            val s = starts.firstOrNull { b in it.used }
            if (s != null) {
                if (s.first === b || current == null || current !== s) {
                    current = s
                    texts.getOrPut(s) { StringBuilder(s.text) }
                    members.getOrPut(s) { s.used.toMutableSet() }
                }
                continue
            }
            val c = current ?: continue
            val t = Formulas.inline(b.text).trim()
            val sb = texts.getValue(c)
            if (sb.endsWith("-") && sb.length >= 2 && sb[sb.length - 2].isLetter() && t.firstOrNull()?.isLowerCase() == true) sb.setLength(sb.length - 1) else sb.append(' ')
            sb.append(t)
            members.getValue(c).add(b)
        }
        // 3. Les appels dans le texte de la page : un exposant, ou un chiffre colle a la fin d'un mot.
        val body0 = blocks.filter { b -> members.values.none { b in it } }.sortedWith(compareBy({ it.rect.top }, { it.rect.left }))
        val replaced = HashMap<TextBlock, String>()
        val notes = ArrayList<Note>()
        val kept = HashSet<TextBlock>()
        var id = firstId
        for ((start, text) in texts) {
            val label = start.label
            val supCall = Scripts.SUP_OPEN + label + Scripts.SUP_CLOSE
            val uniCall = label.map { SUPERSCRIPT_DIGITS[it - '0'] }.joinToString("")
            val glued = Regex("(?<=[\\p{L})\\]»”\"’.,;:!?])" + Regex.escape(label) + "(?![\\d])")
            var found = false
            for (b in body0) {
                val t = replaced[b] ?: b.text
                val call = "[^$id]"
                val n = when {
                    t.contains(supCall) -> t.replaceFirst(supCall, call)
                    uniCall.isNotEmpty() && Regex("(?<=\\S)" + Regex.escape(uniCall) + "(?![⁰¹²³⁴⁵⁶⁷⁸⁹])").containsMatchIn(t) ->
                        Regex("(?<=\\S)" + Regex.escape(uniCall) + "(?![⁰¹²³⁴⁵⁶⁷⁸⁹])").replaceFirst(t, call)
                    glued.containsMatchIn(t) -> glued.replaceFirst(t, call)
                    else -> null
                } ?: continue
                replaced[b] = n
                found = true
                break
            }
            if (found) {
                notes.add(Note(id++, text.toString().trim()))
            } else {
                kept.addAll(members.getValue(start))
            }
        }
        if (notes.isEmpty()) return blocks to emptyList()
        val removed = members.values.flatten().toSet() - kept
        return blocks.filter { it !in removed }.map { b -> replaced[b]?.let { b.copy(text = it) } ?: b } to notes
    }
}
