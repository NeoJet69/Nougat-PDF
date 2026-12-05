package app.nougat.pdf.engine

/*
 * Markdown lu par l'IA (idee reprise de PDF Craft, qui lit les pages avec un modele de vision) :
 * chaque page est donnee en image a l'IA choisie par l'utilisateur (sa cle), qui la recopie en
 * Markdown, formules en LaTeX comprises. Sert surtout aux scans et aux pages pleines de formules,
 * que la lecture du texte du PDF ne sait pas rendre. Rien ne part sans cle et sans geste de l'utilisateur.
 */
object AiMarkdown {
    /** Au-dela, seules les premieres pages sont lues (chaque page coute un appel a l'IA). */
    const val MAX_PAGES = 40

    /** Largeur de l'image envoyee : assez pour lire de petits indices, pas trop pour le prix. */
    const val PAGE_WIDTH = 1600

    val INSTRUCTIONS: String =
        "Transcribe the page in this image into Markdown, exactly as written, in the language of the page (never translate). " +
            "Use # headings for titles, - lists, | tables, **bold** and *italic* only where the page shows them. " +
            "Write every mathematical formula in LaTeX: \$...\$ inside a sentence, \$\$...\$\$ on its own line for a displayed formula. " +
            "Put a footnote as [^1] with its text at the end, and join words cut at the end of a line. " +
            "Ignore page numbers, running headers and footers. For a picture or figure write only its caption, in italics. " +
            "Answer with the Markdown only: no comment, no code fence."

    /** La reponse sans l'enveloppe de code que certains modeles ajoutent malgre la consigne. */
    fun clean(answer: String): String {
        var text = answer.trim()
        if (text.startsWith("```")) {
            text = text.substringAfter('\n', "")
            if (text.trimEnd().endsWith("```")) text = text.trimEnd().removeSuffix("```")
        }
        return text.trim()
    }

    /** Les pages mises bout a bout, separees d'une ligne vide ; une page vide est sautee. */
    fun merge(pages: List<String>, truncated: Boolean = false): String {
        val body = pages.map(::clean).filter { it.isNotEmpty() }.joinToString("\n\n")
        if (body.isEmpty()) return ""
        return if (truncated) "$body\n\n<!-- Nougat PDF : seules les $MAX_PAGES premieres pages ont ete lues. -->\n" else "$body\n"
    }
}
