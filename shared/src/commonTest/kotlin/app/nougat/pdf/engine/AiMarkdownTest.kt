package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AiMarkdownTest {
    @Test
    fun clean_retire_l_enveloppe_de_code() {
        assertEquals("# Titre\n\nTexte", AiMarkdown.clean("```markdown\n# Titre\n\nTexte\n```"))
        assertEquals("Texte", AiMarkdown.clean("  Texte \n"))
    }

    @Test
    fun merge_saute_les_pages_vides_et_note_la_coupure() {
        assertEquals("A\n\nB\n", AiMarkdown.merge(listOf("A", "  ", "```\nB\n```")))
        assertEquals("", AiMarkdown.merge(listOf("", " ")))
        assertTrue(AiMarkdown.merge(listOf("A"), truncated = true).contains("<!--"))
    }

    @Test
    fun la_consigne_demande_du_latex_sans_commentaire() {
        assertTrue(AiMarkdown.INSTRUCTIONS.contains("LaTeX"))
        assertTrue(AiMarkdown.INSTRUCTIONS.contains("no comment"))
    }
}
