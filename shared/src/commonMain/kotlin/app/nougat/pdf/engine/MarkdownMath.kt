package app.nougat.pdf.engine

/*
 * Formules mathematiques pour le Markdown et l'EPUB (idee reprise de PDF Craft) : le texte ecrit dans
 * une police mathematique (Cambria Math, Computer Modern de LaTeX, Symbol, STIX...) ou fait surtout
 * de symboles devient du LaTeX ($...$ dans une phrase, $$...$$ pour une formule seule), avec ses
 * exposants et indices. Dans l'EPUB, le meme LaTeX est redonne en MathML, que les liseuses affichent.
 * Limite : les fractions sur deux etages et les grandes matrices ne sont pas reconstruites.
 */
internal object Formulas {
    const val MATH_OPEN = ''
    const val MATH_CLOSE = ''

    private val MATH_FONT = Regex(
        "(?i)(cmmi|cmsy|cmex|cmbsy|msam|msbm|eufm|rsfs|math|symbol|mtsy|mtmi|mtex|txsy|txmi|txex|pxsy|pxmi|pxex|euclid|esint|wasy)",
    )

    /** Les symboles propres aux formules (les + - = < > du texte courant n'y sont pas). */
    private val SYMBOLS: Map<Char, String> = mapOf(
        'α' to "\\alpha", 'β' to "\\beta", 'γ' to "\\gamma", 'δ' to "\\delta", 'ε' to "\\varepsilon", 'ϵ' to "\\epsilon",
        'ζ' to "\\zeta", 'η' to "\\eta", 'θ' to "\\theta", 'ϑ' to "\\vartheta", 'ι' to "\\iota", 'κ' to "\\kappa",
        'λ' to "\\lambda", 'μ' to "\\mu", 'ν' to "\\nu", 'ξ' to "\\xi", 'π' to "\\pi", 'ϖ' to "\\varpi", 'ρ' to "\\rho",
        'ϱ' to "\\varrho", 'σ' to "\\sigma", 'ς' to "\\varsigma", 'τ' to "\\tau", 'υ' to "\\upsilon", 'φ' to "\\varphi",
        'ϕ' to "\\phi", 'χ' to "\\chi", 'ψ' to "\\psi", 'ω' to "\\omega",
        'Γ' to "\\Gamma", 'Δ' to "\\Delta", 'Θ' to "\\Theta", 'Λ' to "\\Lambda", 'Ξ' to "\\Xi", 'Π' to "\\Pi",
        'Σ' to "\\Sigma", 'Υ' to "\\Upsilon", 'Φ' to "\\Phi", 'Ψ' to "\\Psi", 'Ω' to "\\Omega",
        '∑' to "\\sum", '∏' to "\\prod", '∐' to "\\coprod", '∫' to "\\int", '∬' to "\\iint", '∭' to "\\iiint", '∮' to "\\oint",
        '√' to "\\sqrt", '∞' to "\\infty", '≤' to "\\leq", '≥' to "\\geq", '≠' to "\\neq", '≈' to "\\approx",
        '≡' to "\\equiv", '∈' to "\\in", '∉' to "\\notin", '∋' to "\\ni", '⊂' to "\\subset", '⊃' to "\\supset",
        '⊆' to "\\subseteq", '⊇' to "\\supseteq", '∪' to "\\cup", '∩' to "\\cap", '∀' to "\\forall", '∃' to "\\exists",
        '∄' to "\\nexists", '∂' to "\\partial", '∇' to "\\nabla", '±' to "\\pm", '∓' to "\\mp", '×' to "\\times",
        '÷' to "\\div", '→' to "\\to", '←' to "\\leftarrow", '↔' to "\\leftrightarrow", '⇒' to "\\Rightarrow",
        '⇐' to "\\Leftarrow", '⇔' to "\\Leftrightarrow", '↦' to "\\mapsto", '·' to "\\cdot", '⋅' to "\\cdot",
        '∘' to "\\circ", '⋯' to "\\cdots", '∝' to "\\propto", '∅' to "\\emptyset", '∼' to "\\sim", '≃' to "\\simeq",
        '≅' to "\\cong", '≪' to "\\ll", '≫' to "\\gg", '∧' to "\\wedge", '∨' to "\\vee", '¬' to "\\neg",
        '⊕' to "\\oplus", '⊗' to "\\otimes", 'ℓ' to "\\ell", 'ħ' to "\\hbar", '⟨' to "\\langle", '⟩' to "\\rangle",
        '‖' to "\\|", '⊥' to "\\perp", '∠' to "\\angle",
        'ℝ' to "\\mathbb{R}", 'ℕ' to "\\mathbb{N}", 'ℤ' to "\\mathbb{Z}", 'ℚ' to "\\mathbb{Q}", 'ℂ' to "\\mathbb{C}",
    )

    /** Remplacements simples dans une formule : signes typographiques et caracteres speciaux de LaTeX. */
    private val PLAIN: Map<Char, String> = mapOf(
        '−' to "-", '∗' to "*", '′' to "'", '″' to "''", '…' to "\\ldots", '{' to "\\{", '}' to "\\}", '%' to "\\%",
        '#' to "\\#", '&' to "\\&", '$' to "\\$", '\\' to "\\backslash", '~' to "\\sim",
    )

    private val FUNCTIONS = setOf("sin", "cos", "tan", "cot", "log", "ln", "exp", "lim", "max", "min", "det", "sup", "inf", "arg", "sinh", "cosh", "tanh", "arcsin", "arccos", "arctan")

    /** Vrai si la ligne est (surtout) une formule : police mathematique, ou beaucoup de symboles. */
    fun isMath(b: TextBlock): Boolean {
        val chars = b.text.filter { !it.isWhitespace() && it !in Scripts.SUP_OPEN..Scripts.SUB_CLOSE }
        if (chars.isEmpty()) return false
        val symbols = chars.count { it in SYMBOLS }
        if (b.fontName != null && MATH_FONT.containsMatchIn(b.fontName)) {
            return symbols > 0 || chars.any { it.isLetterOrDigit() || it in "=+-−<>()[]|/'′" }
        }
        return symbols > 0 && (symbols * 10 >= chars.length * 3 || chars.length <= 3)
    }

    /** La ligne prete pour le Markdown : formule en LaTeX entre deux marques, ou « $ » protege. */
    fun mark(b: TextBlock): TextBlock =
        if (isMath(b)) b.copy(text = "$MATH_OPEN${latex(b.text)}$MATH_CLOSE") else if ('$' in b.text) b.copy(text = b.text.replace("$", "\\$")) else b

    /** Le LaTeX d'un texte : symboles en commandes, exposants ^{...}, indices _{...}. */
    fun latex(text: String): String {
        val sb = StringBuilder()
        var i = 0
        var afterCommand = false
        fun add(s: String) {
            if (afterCommand && s.firstOrNull()?.isLetter() == true) sb.append(' ')
            sb.append(s)
            afterCommand = s.startsWith("\\") && s.last().isLetter()
        }
        while (i < text.length) {
            val c = text[i]
            when {
                c == Scripts.SUP_OPEN || c == Scripts.SUB_OPEN -> {
                    val close = if (c == Scripts.SUP_OPEN) Scripts.SUP_CLOSE else Scripts.SUB_CLOSE
                    val end = text.indexOf(close, i + 1).let { if (it < 0) text.length else it }
                    add((if (c == Scripts.SUP_OPEN) "^{" else "_{") + latex(text.substring(i + 1, end)) + "}")
                    i = end + 1
                    continue
                }
                c in SYMBOLS -> add(SYMBOLS.getValue(c))
                c in PLAIN -> add(PLAIN.getValue(c))
                c.isWhitespace() -> { if (sb.isNotEmpty() && sb.last() != ' ') sb.append(' '); afterCommand = false }
                else -> add(c.toString())
            }
            i++
        }
        return sb.toString().trim()
    }

    /** Le texte lisible d'une ligne (formules en $...$), sans se demander si c'est une formule seule. */
    fun inline(text: String): String = finish(text).first

    /**
     * Le Markdown d'un paragraphe : ses formules en $...$, ou tout le paragraphe en $$...$$ si ce
     * n'est qu'une formule (un numero d'equation comme « (3) » est garde).
     */
    fun finish(text: String): Pair<String, Boolean> {
        if (MATH_OPEN !in text) return Scripts.plain(text) to false
        // 1. Morceaux de texte et de formule, dans l'ordre.
        val pieces = ArrayList<Pair<String, Boolean>>()
        var i = 0
        while (i < text.length) {
            val open = text.indexOf(MATH_OPEN, i)
            if (open < 0) { pieces.add(text.substring(i) to false); break }
            if (open > i) pieces.add(text.substring(i, open) to false)
            val close = text.indexOf(MATH_CLOSE, open + 1).let { if (it < 0) text.length else it }
            pieces.add(text.substring(open + 1, close) to true)
            i = close + 1
        }
        // 2. Deux formules separees seulement par des signes, des chiffres ou « sin », « log »... n'en font qu'une.
        val merged = ArrayList<Pair<String, Boolean>>()
        for (p in pieces) {
            val last = merged.lastOrNull()
            if (p.second && last != null && !last.second && merged.size >= 2 && merged[merged.size - 2].second && glue(last.first)) {
                merged.removeAt(merged.lastIndex)
                val before = merged.removeAt(merged.lastIndex).first
                merged.add("$before ${glueLatex(last.first)} ${p.first}".replace(Regex(" {2,}"), " ").trim() to true)
            } else if (p.second && last != null && last.second) {
                merged[merged.size - 1] = "${last.first} ${p.first}" to true
            } else {
                merged.add(p)
            }
        }
        // 3. Une formule seule sur son paragraphe (avec au plus un numero) : formule a part.
        val words = merged.filter { !it.second }.joinToString(" ") { it.first }.trim()
        val number = Regex("^\\(?\\d{1,3}(\\.\\d{1,3})?\\)?$")
        if (merged.count { it.second } == 1 && (words.isEmpty() || number.matches(words))) {
            val formula = merged.first { it.second }.first
            val tag = if (words.isEmpty()) "" else " \\qquad " + words
            return "$$$formula$tag$$" to true
        }
        return merged.joinToString("") { (t, math) -> if (math) "$" + t + "$" else Scripts.plain(t) } to false
    }

    private fun glue(between: String): Boolean {
        val words = Regex("\\p{L}+").findAll(between).map { it.value }.toList()
        return words.all { it in FUNCTIONS } && between.length <= 12
    }

    private fun glueLatex(between: String): String =
        latex(Scripts.plain(between).replace("\\$", "$")).replace(Regex("\\b(" + FUNCTIONS.joinToString("|") + ")\\b")) { "\\" + it.value }

    // ---- MathML pour l'EPUB ----------------------------------------------------------------------

    private val REVERSE: Map<String, Char> = SYMBOLS.entries.filter { it.value.startsWith("\\") && it.value.drop(1).all(Char::isLetter) }
        .associate { it.value.drop(1) to it.key } + mapOf("epsilon" to 'ϵ', "ldots" to '…', "le" to '≤', "ge" to '≥', "ne" to '≠', "sim" to '∼', "backslash" to '\\')

    private val GREEK = "αβγδεϵζηθϑικλμνξπϖρϱσςτυφϕχψωΓΔΘΛΞΠΣΥΦΨΩℓħ"

    /** Le MathML d'une formule LaTeX ecrite par [latex] (et des formules simples tapees a la main). */
    fun mathml(latex: String, display: Boolean): String {
        val body = MathMl(latex).sequence()
        val mode = if (display) "block" else "inline"
        return "<math xmlns=\"http://www.w3.org/1998/Math/MathML\" display=\"$mode\" alttext=\"${EpubWriter.xml(latex)}\"><mrow>$body</mrow></math>"
    }

    private class MathMl(val s: String) {
        var i = 0

        fun sequence(): String {
            val sb = StringBuilder()
            while (true) {
                skipSpaces()
                if (i >= s.length || s[i] == '}') break
                sb.append(withScripts(atom()))
            }
            return sb.toString()
        }

        private fun skipSpaces() {
            while (i < s.length && s[i] == ' ') i++
        }

        private fun withScripts(base: String): String {
            var sup: String? = null
            var sub: String? = null
            while (true) {
                skipSpaces()
                if (i < s.length && s[i] == '^' && sup == null) { i++; sup = atom() } else if (i < s.length && s[i] == '_' && sub == null) { i++; sub = atom() } else break
            }
            return when {
                sup != null && sub != null -> "<msubsup>$base$sub$sup</msubsup>"
                sup != null -> "<msup>$base$sup</msup>"
                sub != null -> "<msub>$base$sub</msub>"
                else -> base
            }
        }

        private fun group(): String {
            skipSpaces()
            if (i < s.length && s[i] == '{') {
                i++
                val inner = sequence()
                if (i < s.length && s[i] == '}') i++
                return "<mrow>$inner</mrow>"
            }
            return atom()
        }

        private fun atom(): String {
            skipSpaces()
            if (i >= s.length) return "<mrow/>"
            val c = s[i]
            return when {
                c == '{' -> group()
                c == '\\' -> command()
                c.isDigit() -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || (s[i] == '.' && i + 1 < s.length && s[i + 1].isDigit()))) i++
                    "<mn>${s.substring(start, i)}</mn>"
                }
                c.isLetter() -> { i++; "<mi>${x(c.toString())}</mi>" }
                c == '\'' -> { i++; "<mo>′</mo>" }
                else -> { i++; "<mo>${x(c.toString())}</mo>" }
            }
        }

        private fun command(): String {
            i++ // la barre oblique
            if (i >= s.length) return "<mo>\\</mo>"
            if (!s[i].isLetter()) {
                val c = s[i++]
                return if (c == ',' || c == ';' || c == ' ' || c == '!') "" else "<mo>${x(if (c == '|') "‖" else c.toString())}</mo>"
            }
            val start = i
            while (i < s.length && s[i].isLetter()) i++
            val name = s.substring(start, i)
            return when (name) {
                "sqrt" -> "<msqrt>${group()}</msqrt>"
                "frac" -> { val a = group(); val b = group(); "<mfrac>$a$b</mfrac>" }
                "mathbb" -> "<mi mathvariant=\"double-struck\">${x(rawGroup())}</mi>"
                "hat" -> { val a = group(); "<mover>$a<mo>^</mo></mover>" }
                "qquad", "quad" -> "<mspace width=\"${if (name == "quad") 1 else 2}em\"/>"
                in FUNCTIONS -> "<mi>$name</mi>"
                else -> {
                    val symbol = REVERSE[name]
                    when {
                        symbol == null -> "<mi>${x(name)}</mi>"
                        symbol in GREEK -> "<mi>$symbol</mi>"
                        else -> "<mo>${x(symbol.toString())}</mo>"
                    }
                }
            }
        }

        private fun rawGroup(): String {
            skipSpaces()
            if (i < s.length && s[i] == '{') {
                val end = s.indexOf('}', i).let { if (it < 0) s.length else it }
                val t = s.substring(i + 1, end)
                i = (end + 1).coerceAtMost(s.length)
                return t
            }
            return if (i < s.length) s[i++].toString() else ""
        }

        private fun x(t: String) = EpubWriter.xml(t)
    }
}
