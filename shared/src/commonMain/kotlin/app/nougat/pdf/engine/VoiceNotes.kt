package app.nougat.pdf.engine

/*
 * Assistant de prise de notes vocales : une reunion ou un appel est transcrit phrase par phrase
 * (reconnaissance vocale de l'appareil), chaque phrase avec la personne qui parle, puis tout devient
 * un PDF (titre, date, participants, resume facultatif, transcription).
 */

/** Ecoute le micro et transcrit (Android : reconnaissance vocale ; Windows : System.Speech). */
interface Transcriber {
    /**
     * Commence l'ecoute en langue [language] (fr, de, en...). [onPartial] : le texte en cours de
     * reconnaissance ; [onFinal] : une phrase terminee ; [onError] : un probleme (micro, langue).
     * Les rappels peuvent arriver sur n'importe quel fil.
     */
    fun start(language: String, onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (String) -> Unit)

    fun stop()

    /** Vrai si la plateforme sait telecharger la langue de reconnaissance (Android). */
    val canInstallLanguage: Boolean get() = false

    /**
     * Lance le telechargement de la langue [language], ou ouvre les reglages vocaux du telephone.
     * Vrai si un telechargement a demarre, faux si seuls les reglages se sont ouverts.
     */
    fun installLanguage(language: String): Boolean = false
}

/** Une phrase dite par la personne [speaker] (0, 1, 2...) a [seconds] secondes du debut. */
data class VoiceSegment(val speaker: Int, val text: String, val seconds: Int)

object VoiceNotes {
    /** « 1:05 » ou « 1:02:05 ». */
    fun clock(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}" else "$m:${s.toString().padStart(2, '0')}"
    }

    /** Les phrases qui se suivent dites par la meme personne forment un seul paragraphe. */
    fun merged(segments: List<VoiceSegment>): List<VoiceSegment> {
        val out = ArrayList<VoiceSegment>()
        for (s in segments) {
            val t = s.text.trim()
            if (t.isEmpty()) continue
            val last = out.lastOrNull()
            if (last != null && last.speaker == s.speaker) {
                out[out.size - 1] = last.copy(text = joinSentence(last.text, t))
            } else {
                out.add(s.copy(text = capitalize(t)))
            }
        }
        return out
    }

    private fun capitalize(t: String) = t.replaceFirstChar { it.uppercaseChar() }

    private fun joinSentence(a: String, b: String): String {
        val end = a.trimEnd()
        val sep = if (end.isNotEmpty() && end.last() in ".!?…") " " else ". "
        return end + sep + capitalize(b)
    }

    /**
     * Le Markdown du compte rendu : [title], [subtitle] (date et duree), participants, le resume
     * [summary] s'il y en a un (deja en Markdown), puis la transcription.
     */
    fun markdown(
        title: String,
        subtitle: String,
        speakers: List<String>,
        segments: List<VoiceSegment>,
        summary: String?,
        participantsLabel: String,
        summaryLabel: String,
        transcriptLabel: String,
    ): String = buildString {
        append("# ").append(title.trim()).append("\n\n")
        if (subtitle.isNotBlank()) append("*").append(subtitle.trim()).append("*\n\n")
        val used = merged(segments).map { it.speaker }.distinct().sorted()
        if (used.size > 1) {
            append("**").append(participantsLabel).append("** ")
            append(used.joinToString(", ") { speakers.getOrElse(it) { "${it + 1}" } }).append("\n\n")
        }
        if (!summary.isNullOrBlank()) {
            append("## ").append(summaryLabel).append("\n\n").append(summary.trim()).append("\n\n")
        }
        append("## ").append(transcriptLabel).append("\n\n")
        for (s in merged(segments)) {
            append("**").append(speakers.getOrElse(s.speaker) { "${s.speaker + 1}" }).append("** (")
                .append(clock(s.seconds)).append(") : ").append(s.text.replace("\n", " ")).append("\n\n")
        }
    }.trimEnd() + "\n"

    /** Le texte envoye a l'IA pour le resume : une ligne par paragraphe, avec la personne. */
    fun transcriptForAi(speakers: List<String>, segments: List<VoiceSegment>): String =
        merged(segments).joinToString("\n") { s -> "${speakers.getOrElse(s.speaker) { i -> "${i + 1}" }}: ${s.text}" }

    /** Consigne pour l'IA (Claude ou Gemini Nano) : resume, decisions et taches, dans la langue [languageName]. */
    fun summaryInstructions(languageName: String): String =
        "You receive the transcript of a meeting or phone call (one line per speaker turn). " +
            "Write in $languageName, in Markdown, without any title line: first a short summary (3 to 6 bullet points " +
            "starting with '- '), then a line '**Decisions**' (translated) followed by bullet points, then a line " +
            "'**To do**' (translated) followed by bullet points with who does what and when if said. " +
            "Use only facts from the transcript. If a part is empty, write '- none' (translated)."

    /** La reponse de l'IA nettoyee : sans bloc de code, sans titre de premier niveau. */
    fun cleanSummary(answer: String): String =
        answer.replace("```markdown", "").replace("```", "").lines()
            .filterNot { it.trimStart().startsWith("# ") }
            .joinToString("\n").trim()
}
