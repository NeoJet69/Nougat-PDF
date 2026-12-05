package app.nougat.pdf.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DocCompareTest {
    private fun lines(vararg pages: List<String>) = pages.flatMapIndexed { p, l -> l.map { CompareLine(p, it) } }

    private val labels = DocCompare.Labels(
        title = "Comparaison", subtitle = "a.pdf et b.pdf", summary = "{0} modifies, {1} ajoutes, {2} retires",
        identical = "Identiques", page = "Page {0}", added = "Ajoute :", removed = "Retire :", before = "Avant :", after = "Apres :",
    )

    @Test
    fun finds_changed_added_and_removed_passages() {
        val old = lines(listOf("Devis 12", "Lieu Sion", "Peinture 1200 francs", "Delai 3 semaines"), listOf("Merci", "Fin"))
        val new = lines(listOf("Devis 12", "Client Dupont", "Lieu Sion", "Peinture 1350 francs", "Delai 3 semaines"), listOf("Fin"))
        val changes = DocCompare.changes(old, new)
        assertEquals(listOf(CompareChange.Kind.Added, CompareChange.Kind.Changed, CompareChange.Kind.Removed), changes.map { it.kind })
        val md = DocCompare.markdown(changes, labels)
        assertTrue(md.contains("Avant : Peinture **1200** francs"), md)
        assertTrue(md.contains("Apres : Peinture **1350** francs"), md)
        assertTrue(md.contains("1 modifies, 1 ajoutes, 1 retires"), md)
        assertTrue(md.contains("### Page 2"), md)
    }

    @Test
    fun identical_documents_say_so() {
        val a = lines(listOf("Un", "Deux"))
        assertEquals(emptyList(), DocCompare.changes(a, a))
        assertTrue(DocCompare.markdown(emptyList(), labels).contains("Identiques"))
    }

    @Test
    fun diff_rebuilds_the_new_list_and_is_minimal() {
        val rnd = Random(7)
        repeat(50) {
            val a = List(rnd.nextInt(0, 40)) { rnd.nextInt(0, 6) }
            val b = List(rnd.nextInt(0, 40)) { rnd.nextInt(0, 6) }
            val ops = DocCompare.diff(a, b)
            val rebuilt = ArrayList<Int>()
            var i = 0
            var j = 0
            for (op in ops) when (op) {
                DocCompare.Op.Same -> { assertEquals(a[i], b[j]); rebuilt.add(a[i]); i++; j++ }
                DocCompare.Op.Remove -> i++
                DocCompare.Op.Add -> rebuilt.add(b[j++])
            }
            assertEquals(b, rebuilt)
            assertEquals(a.size, i)
            // Minimal : autant de lignes gardees que la plus longue suite commune.
            assertEquals(lcs(a, b), ops.count { it == DocCompare.Op.Same })
        }
    }

    @Test
    fun markdown_characters_in_the_text_stay_plain() {
        val md = DocCompare.markdown(DocCompare.changes(lines(listOf("a")), lines(listOf("a", "prix *net* 5_000"))), labels)
        assertTrue(md.contains("**prix \\*net\\* 5\\_000**"), md)
        val spans = MarkdownParser.inline("prix \\*net\\* 5\\_000")
        assertEquals("prix *net* 5_000", spans.joinToString("") { it.text })
    }

    private fun lcs(a: List<Int>, b: List<Int>): Int {
        val t = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
            t[i][j] = if (a[i] == b[j]) t[i + 1][j + 1] + 1 else maxOf(t[i + 1][j], t[i][j + 1])
        }
        return t[0][0]
    }
}
