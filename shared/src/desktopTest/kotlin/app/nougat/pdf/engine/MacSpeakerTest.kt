package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MacSpeakerTest {
    // Extrait de « say -v ? » sur un Mac en francais (noms de voix traduits entre parentheses).
    private val sample = listOf(
        "Albert              en_US    # Hello! My name is Albert.",
        "Amélie              fr_CA    # Bonjour! Je m’appelle Amélie.",
        "Anna                de_DE    # Hallo! Ich heiße Anna.",
        "Bad News            en_US    # Hello! My name is Bad News.",
        "Eddy (Français (France)) fr_FR    # Bonjour, je m’appelle Eddy.",
        "Flo (Allemand (Allemagne)) de_DE    # Hallo! Ich heiße Flo.",
        "Samantha            en_US    # Hello! My name is Samantha.",
        "Thomas              fr_FR    # Bonjour, je m’appelle Thomas.",
        "Wobble              en_US    # Hello! My name is Wobble.",
        "Zarvox              en_US    # Hello! My name is Zarvox.",
    )

    @Test
    fun choisitUneVoixNaturelleParLangue() {
        val voices = MacSpeaker.pickVoices(sample)
        assertEquals("Thomas", voices["fr"])
        assertEquals("Anna", voices["de"])
        assertEquals("Samantha", voices["en"])
        assertNull(voices["it"])
    }

    @Test
    fun eviteLesVoixPourSAmuser() {
        val voices = MacSpeaker.pickVoices(sample.filter { "Samantha" !in it })
        // Il ne reste que des voix pour s'amuser en anglais : on en prend une plutot que rien.
        assertEquals(true, voices["en"] in setOf("Albert", "Bad News", "Wobble", "Zarvox"))
        assertEquals("Eddy (Français (France))", MacSpeaker.pickVoices(sample.filter { "Thomas" !in it && "Amélie" !in it })["fr"])
    }
}
