package app.nougat.pdf.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

/**
 * Les voix du Mac : la commande « say », installee avec macOS, sans Internet. La voix est choisie
 * d'apres la langue du texte ; d'autres voix s'ajoutent dans Reglages Systeme, Accessibilite,
 * Contenu enonce.
 */
internal class MacSpeaker : Speaker {
    override var rate = 1f

    @Volatile
    private var process: Process? = null

    /** La meilleure voix installee pour chaque langue (« fr » vers « Thomas »), lue une seule fois. */
    private val voices: Map<String, String> by lazy {
        runCatching {
            val p = ProcessBuilder("say", "-v", "?").redirectErrorStream(true).start()
            val lines = p.inputStream.bufferedReader(Charsets.UTF_8).readLines()
            p.waitFor()
            pickVoices(lines)
        }.getOrDefault(emptyMap())
    }

    override suspend fun speak(text: String, language: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return true
        val voice = voices[language.lowercase().substringBefore('-').substringBefore('_')] ?: return false
        // Vitesse de « say » : en mots par minute, environ 180 a la vitesse normale.
        val wordsPerMinute = (180 * rate).toInt().coerceIn(90, 450)
        return withContext(Dispatchers.IO) {
            val p = ProcessBuilder("say", "-v", voice, "-r", wordsPerMinute.toString()).redirectErrorStream(true).start()
            process = p
            try {
                // Le texte passe par l'entree du processus : pas de limite de longueur ni de souci d'accents.
                p.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(clean) }
                runInterruptible { p.waitFor() } == 0
            } finally {
                // Coroutine annulee (bouton Arreter) : la voix s'arrete aussi.
                p.destroy()
                if (process === p) process = null
            }
        }
    }

    override fun stop() {
        process?.destroy()
        process = null
    }

    companion object {
        val supported: Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac")

        /** Ligne de « say -v ? » : « Thomas   fr_FR    # Bonjour... » ou « Eddy (Français (France)) fr_FR # ... ». */
        private val VOICE_LINE = Regex("""^(.+?)\s+([a-z]{2,3})[_-]([A-Za-z0-9_-]+)\s*$""")

        /** Voix naturelles connues, preferees aux autres. */
        private val PREFERRED = setOf(
            "Thomas", "Audrey", "Amélie", "Anna", "Alice", "Federica", "Samantha", "Daniel", "Karen",
            "Mónica", "Paulina", "Joana", "Luciana", "Xander", "Ellen",
        )

        /** Voix pour s'amuser (cloches, chuchotement...) : jamais choisies pour lire un document. */
        private val NOVELTY = setOf(
            "Albert", "Bad News", "Bahh", "Bells", "Boing", "Bubbles", "Cellos", "Good News", "Jester",
            "Organ", "Superstar", "Trinoids", "Whisper", "Wobble", "Zarvox", "Junior", "Ralph", "Kathy", "Fred",
        )

        /** Pays prefere pour une langue (francais de France ou de Suisse plutot que du Canada). */
        private val PREFERRED_REGION = mapOf("fr" to setOf("FR", "CH"), "de" to setOf("DE", "CH"), "pt" to setOf("PT"), "es" to setOf("ES"))

        fun pickVoices(lines: List<String>): Map<String, String> {
            data class Voice(val name: String, val language: String, val region: String)
            val all = lines.mapNotNull { line ->
                val m = VOICE_LINE.find(line.substringBefore('#').trimEnd()) ?: return@mapNotNull null
                Voice(m.groupValues[1].trim(), m.groupValues[2], m.groupValues[3].substringBefore('-').substringBefore('_'))
            }
            return all.groupBy { it.language }.mapValues { (language, list) ->
                list.minBy { v ->
                    val base = v.name.substringBefore(" (")
                    val quality = when {
                        base in PREFERRED -> 0
                        base in NOVELTY -> 3
                        " (" !in v.name -> 1
                        else -> 2
                    }
                    val region = if (PREFERRED_REGION[language]?.contains(v.region) == true) 0 else 1
                    quality * 2 + region
                }.name
            }
        }
    }
}
