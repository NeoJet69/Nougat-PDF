package app.nougat.pdf.engine

/*
 * Notes de frais : chaque page du document est un ticket (photo, scan). On lit le texte de chaque
 * page (reconnu par l'OCR au besoin) et on en tire le commerce, la date, le total et la TVA. Le
 * resultat devient une page recapitulative (en tete du PDF) et un tableau CSV pour la compta.
 */

/** Un ticket : ce qui a ete trouve (null si rien de sur). Montants en centimes. */
data class Expense(
    val page: Int,
    val merchant: String?,
    val date: String?,
    val totalCents: Long?,
    val vatCents: Long?,
    val vatRate: String?,
    val currency: String?,
)

object ExpenseParser {
    private val AMOUNT = Regex("""(?<![\d.,'])(\d{1,3}(?:['’ .]\d{3})*|\d+)[.,](\d{2})(?![\d])""")
    private val DATE_DMY = Regex("""(?<!\d)(\d{1,2})[./-](\d{1,2})[./-](\d{4}|\d{2})(?!\d)""")
    private val DATE_YMD = Regex("""(?<!\d)(\d{4})-(\d{2})-(\d{2})(?!\d)""")
    private val TOTAL_WORDS = Regex(
        """(?i)\b(total|totale|totaal|summe|gesamt|betrag|montant|à payer|a payer|zu zahlen|da pagare|importe|amount due|grand total|net à payer)\b""",
    )
    private val SUBTOTAL = Regex("""(?i)(sous[- ]total|subtotal|zwischensumme|subtotale|rendu|rückgeld|change|resto|cash|espèces|bar\b)""")
    private val VAT_WORDS = Regex("""(?i)\b(tva|mwst|mw\.st|ust|iva|vat|btw|moms|tax)\b""")
    private val RATE = Regex("""(\d{1,2}(?:[.,]\d{1,2})?)\s?%""")

    /** Lit un ticket : [text] est le texte de la page, ligne par ligne. */
    fun parse(page: Int, text: String): Expense {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return Expense(
            page = page,
            merchant = merchant(lines),
            date = date(text),
            totalCents = total(lines),
            vatCents = vat(lines)?.first,
            vatRate = vat(lines)?.second,
            currency = currency(text),
        )
    }

    /** Les montants d'une ligne, en centimes. */
    fun amounts(line: String): List<Long> = AMOUNT.findAll(line).mapNotNull { m ->
        val whole = m.groupValues[1].filter(Char::isDigit).toLongOrNull() ?: return@mapNotNull null
        whole * 100 + m.groupValues[2].toLong()
    }.toList()

    /** Le total : le plus grand montant d'une ligne « Total » (sans sous-total ni rendu), sinon le plus grand du ticket. */
    private fun total(lines: List<String>): Long? {
        val candidates = lines.indices.filter { TOTAL_WORDS.containsMatchIn(lines[it]) && !SUBTOTAL.containsMatchIn(lines[it]) && !VAT_WORDS.containsMatchIn(lines[it]) }
        val onTotal = candidates.flatMap { i ->
            // Le montant est parfois sur la ligne suivante (colonnes lues l'une apres l'autre).
            amounts(lines[i]).ifEmpty { lines.getOrNull(i + 1)?.let(::amounts).orEmpty() }
        }
        return onTotal.maxOrNull() ?: lines.filterNot { SUBTOTAL.containsMatchIn(it) }.flatMap(::amounts).maxOrNull()
    }

    /** La TVA : le montant et le taux d'une ligne TVA/MWST (le plus petit montant de la ligne). */
    private fun vat(lines: List<String>): Pair<Long, String?>? {
        for (line in lines) {
            if (!VAT_WORDS.containsMatchIn(line)) continue
            val rate = RATE.find(line)?.groupValues?.get(1)?.replace(',', '.')
            val values = amounts(line.replace(RATE, " "))
            // Sur une ligne « TVA 8.1% de 100.00 = 8.10 », la TVA est le plus petit montant.
            val amount = values.minOrNull() ?: continue
            return amount to rate
        }
        return null
    }

    /** La date : jour.mois.annee (ou annee-mois-jour), rendue en JJ.MM.AAAA. */
    fun date(text: String): String? {
        DATE_YMD.find(text)?.let { m ->
            val (y, mo, d) = m.destructured
            if (valid(d.toInt(), mo.toInt())) return "${d.padStart(2, '0')}.$mo.$y"
        }
        for (m in DATE_DMY.findAll(text)) {
            val (d, mo, yRaw) = m.destructured
            if (!valid(d.toInt(), mo.toInt())) continue
            val y = if (yRaw.length == 2) "20$yRaw" else yRaw
            return "${d.padStart(2, '0')}.${mo.padStart(2, '0')}.$y"
        }
        return null
    }

    private fun valid(day: Int, month: Int) = day in 1..31 && month in 1..12

    /** Le commerce : la premiere ligne surtout faite de lettres, en haut du ticket. */
    private fun merchant(lines: List<String>): String? = lines.take(6).firstOrNull { l ->
        val letters = l.count { it.isLetter() }
        letters >= 3 && letters >= l.length / 2 && DATE_DMY.find(l) == null && !TOTAL_WORDS.containsMatchIn(l)
    }?.take(60)

    private fun currency(text: String): String? = when {
        Regex("""(?i)\bCHF\b|\bFr\.""").containsMatchIn(text) -> "CHF"
        text.contains('€') || Regex("""(?i)\bEUR\b""").containsMatchIn(text) -> "EUR"
        text.contains('£') || Regex("""(?i)\bGBP\b""").containsMatchIn(text) -> "GBP"
        text.contains('$') || Regex("""(?i)\bUSD\b""").containsMatchIn(text) -> "USD"
        else -> null
    }

    /** 1234 -> « 12.34 ». */
    fun money(cents: Long?): String = cents?.let { "${it / 100}.${(it % 100).toString().padStart(2, '0')}" }.orEmpty()

    /** Textes du recapitulatif, dans la langue de l'appli. */
    class Labels(
        val title: String,
        val subtitle: String,
        val page: String,
        val merchant: String,
        val date: String,
        val total: String,
        val vat: String,
        val sum: String,
        val unknown: String,
        val check: String,
    )

    /** La page recapitulative, en Markdown : un tableau par ticket, puis les totaux par monnaie. */
    fun markdown(expenses: List<Expense>, labels: Labels): String = buildString {
        append("# ").append(labels.title).append("\n\n")
        append("*").append(labels.subtitle).append("*\n\n")
        append("| ").append(listOf(labels.page, labels.merchant, labels.date, labels.total, labels.vat).joinToString(" | ")).append(" |\n")
        append("|---|---|---|---|---|\n")
        for (e in expenses) {
            val cur = e.currency?.let { " $it" }.orEmpty()
            append("| ").append(e.page + 1)
                .append(" | ").append(cell(e.merchant ?: labels.unknown))
                .append(" | ").append(e.date ?: labels.unknown)
                .append(" | ").append(if (e.totalCents != null) money(e.totalCents) + cur else labels.unknown)
                .append(" | ").append(if (e.vatCents != null) money(e.vatCents) + cur + (e.vatRate?.let { " ($it %)" }.orEmpty()) else "")
                .append(" |\n")
        }
        append("\n")
        for ((cur, list) in expenses.filter { it.totalCents != null }.groupBy { it.currency.orEmpty() }) {
            val total = list.sumOf { it.totalCents ?: 0 }
            val vat = list.sumOf { it.vatCents ?: 0 }
            val c = if (cur.isEmpty()) "" else " $cur"
            append("**").append(labels.sum).append(" :** ").append(money(total)).append(c)
            if (vat > 0) append(" (").append(labels.vat).append(" ").append(money(vat)).append(c).append(")")
            append("\n\n")
        }
        append(labels.check).append("\n")
    }

    /** Le tableau CSV (separateur « ; », lu tel quel par Excel en Suisse et en France). */
    fun csv(expenses: List<Expense>, headers: List<String>): String = buildString {
        append(headers.joinToString(";") { csvCell(it) }).append("\r\n")
        for (e in expenses) {
            append(
                listOf(
                    (e.page + 1).toString(), e.merchant.orEmpty(), e.date.orEmpty(), money(e.totalCents),
                    money(e.vatCents), e.vatRate.orEmpty(), e.currency.orEmpty(),
                ).joinToString(";") { csvCell(it) },
            ).append("\r\n")
        }
    }

    private fun csvCell(s: String): String = if (s.any { it == ';' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    private fun cell(s: String) = s.replace("|", "\\|").replace("*", "\\*").replace("_", "\\_")
}
