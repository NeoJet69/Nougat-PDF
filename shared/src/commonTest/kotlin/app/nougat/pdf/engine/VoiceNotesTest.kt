package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VoiceNotesTest {
    private val speakers = listOf("Dylan", "Client")

    @Test
    fun clock_is_short() {
        assertEquals("0:07", VoiceNotes.clock(7))
        assertEquals("12:05", VoiceNotes.clock(725))
        assertEquals("1:00:05", VoiceNotes.clock(3605))
    }

    @Test
    fun turns_of_the_same_person_are_merged_into_sentences() {
        val m = VoiceNotes.merged(listOf(VoiceSegment(0, "bonjour", 0), VoiceSegment(0, "on commence lundi", 3), VoiceSegment(1, "d'accord", 8)))
        assertEquals(2, m.size)
        assertEquals("Bonjour. On commence lundi", m[0].text)
        assertEquals("D'accord", m[1].text)
    }

    @Test
    fun markdown_has_title_participants_summary_and_transcript() {
        val md = VoiceNotes.markdown(
            "Chantier Dupont", "5 décembre, durée 2:10", speakers,
            listOf(VoiceSegment(0, "le carrelage arrive mardi", 4), VoiceSegment(1, "parfait", 10)),
            "- Livraison mardi", "Participants :", "Résumé", "Transcription",
        )
        assertTrue(md.startsWith("# Chantier Dupont\n"), md)
        assertTrue(md.contains("**Participants :** Dylan, Client"), md)
        assertTrue(md.contains("## Résumé\n\n- Livraison mardi"), md)
        assertTrue(md.contains("**Dylan** (0:04) : Le carrelage arrive mardi"), md)
        val blocks = MarkdownParser.parse(md)
        assertEquals(3, blocks.count { it is MdBlock.Heading })
    }

    @Test
    fun one_speaker_means_no_participants_line() {
        val md = VoiceNotes.markdown("Idée", "", speakers, listOf(VoiceSegment(0, "note", 0)), null, "Participants :", "Résumé", "Transcription")
        assertFalse(md.contains("Participants"))
        assertFalse(md.contains("Résumé"))
    }

    @Test
    fun ai_answer_is_cleaned() {
        assertEquals("- a\n**Decisions**", VoiceNotes.cleanSummary("```markdown\n# Résumé\n- a\n**Decisions**\n```"))
    }
}
