package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExpensesTest {
    private val coop = """
        Coop Pronto Sion
        Rue du Rhone 12
        12.11.2026 18:42
        Pain complet        3.20
        Fromage            12.90
        Sous-total         16.10
        Total CHF          16.10
        Espèces            20.00
        Rendu               3.90
        MWST 2.6% de 15.69   0.41
    """.trimIndent()

    @Test
    fun reads_a_swiss_receipt() {
        val e = ExpenseParser.parse(0, coop)
        assertEquals("Coop Pronto Sion", e.merchant)
        assertEquals("12.11.2026", e.date)
        assertEquals(1610L, e.totalCents)
        assertEquals(41L, e.vatCents)
        assertEquals("2.6", e.vatRate)
        assertEquals("CHF", e.currency)
    }

    @Test
    fun reads_a_french_receipt_with_comma_amounts_and_the_total_on_the_next_line() {
        val e = ExpenseParser.parse(1, "Boulangerie Martin\n03/02/26\nCroissant 1,20\nTOTAL\n4,80 €\nTVA 5,5 % 0,25")
        assertEquals("03.02.2026", e.date)
        assertEquals(480L, e.totalCents)
        assertEquals(25L, e.vatCents)
        assertEquals("EUR", e.currency)
    }

    @Test
    fun thousands_separators_and_iso_dates() {
        assertEquals(listOf(123450L), ExpenseParser.amounts("Total 1'234.50"))
        assertEquals("05.03.2026", ExpenseParser.date("Datum 2026-03-05"))
    }

    @Test
    fun summary_and_csv() {
        val list = listOf(ExpenseParser.parse(0, coop), Expense(1, "Kiosque; Gare", null, 550, null, null, "CHF"))
        val labels = ExpenseParser.Labels("Note de frais", "2 tickets", "Page", "Commerce", "Date", "Total", "TVA", "Somme", "?", "A verifier")
        val md = ExpenseParser.markdown(list, labels)
        assertTrue(md.contains("**Somme :** 21.60 CHF (TVA 0.41 CHF)"), md)
        val csv = ExpenseParser.csv(list, listOf("Page", "Commerce", "Date", "Total", "TVA", "Taux", "Monnaie"))
        assertTrue(csv.contains("2;\"Kiosque; Gare\";;5.50;;;CHF"), csv)
    }
}
