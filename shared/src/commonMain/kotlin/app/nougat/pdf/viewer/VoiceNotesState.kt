package app.nougat.pdf.viewer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nougat.pdf.engine.VoiceSegment

/** L'ecran des notes vocales : enregistrement en cours, personnes, phrases transcrites. */
class VoiceNotesState {
    var open by mutableStateOf(false)
    var recording by mutableStateOf(false)

    /** La personne qui parle en ce moment (index dans [speakers]). */
    var speaker by mutableIntStateOf(0)
    val speakers = mutableStateListOf<String>()
    val segments = mutableStateListOf<VoiceSegment>()

    /** Le texte en cours de reconnaissance (pas encore une phrase terminee). */
    var partial by mutableStateOf("")

    /** Secondes enregistrees (toutes les prises mises bout a bout). */
    var elapsed by mutableIntStateOf(0)
    var title by mutableStateOf("")
    var summarize by mutableStateOf(true)
    var warning: String? by mutableStateOf(null)

    /** La langue de reconnaissance manque : proposer de la telecharger. */
    var languageMissing by mutableStateOf(false)

    fun reset(defaultTitle: String, names: List<String>) {
        recording = false
        speaker = 0
        speakers.clear()
        speakers.addAll(names)
        segments.clear()
        partial = ""
        elapsed = 0
        title = defaultTitle
        warning = null
        languageMissing = false
    }
}
