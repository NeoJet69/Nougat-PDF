package app.nougat.pdf.engine

import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopCompareTest {
    private val dir = createTempDirectory("nougat-cmp").toFile()
    private val engine = DesktopPdfEngine()

    private suspend fun pdf(name: String, vararg lines: String): String {
        val path = File(dir, name).path
        engine.create(path) { doc ->
            doc.insertBlankPage(0, A4_WIDTH, A4_HEIGHT)
            doc.draw(0) { c -> lines.forEachIndexed { i, t -> c.text(60f, 780f - i * 30f, t, 12f, 0xFF000000.toInt()) } }
        }
        return path
    }

    private suspend fun linesOf(path: String) =
        engine.open(path).use { d -> DocCompare.lines((0 until d.pageCount).map { d.textBlocks(it) }) }

    @Test
    fun two_versions_of_a_quote_show_the_changed_price() = runTest {
        val before = linesOf(pdf("v1.pdf", "Devis 2026-14", "Peinture des volets 1200 francs", "Delai 3 semaines"))
        val after = linesOf(pdf("v2.pdf", "Devis 2026-14", "Peinture des volets 1350 francs", "Delai 3 semaines"))
        val changes = DocCompare.changes(before, after)
        assertEquals(1, changes.size, changes.toString())
        val (left, right) = DocCompare.words(changes[0].removed.joinToString(" ") { it.text }, changes[0].added.joinToString(" ") { it.text })
        assertEquals(listOf("1200"), left.filter { it.changed }.map { it.text })
        assertTrue(right.any { it.changed && it.text == "1350" })
    }
}
