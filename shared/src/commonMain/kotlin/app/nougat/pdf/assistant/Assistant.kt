package app.nougat.pdf.assistant

import app.nougat.pdf.i18n.Str

/*
 * L'assistant Nougat : Claude, branche sur le document ouvert.
 *
 * Chaque utilisateur utilise SA propre cle API Anthropic (console.anthropic.com) : c'est lui qui
 * paie sa consommation, jamais l'auteur de l'app. La cle reste sur l'appareil.
 *
 * Le code commun decrit les outils (lire une page, modifier une ligne, ajouter du texte...) et
 * l'interface ; la plateforme fournit [AssistantEngine], qui parle a l'API avec le SDK officiel.
 */

data class AssistantSettings(val apiKey: String, val model: String, val provider: AiProvider = AiProvider.Claude)

/**
 * Les fournisseurs d'IA possibles, chacun avec la cle de l'utilisateur. Claude passe par le SDK
 * officiel d'Anthropic ; les quatre autres parlent la meme langue (API « compatible OpenAI »).
 */
enum class AiProvider(
    val id: String,
    val displayName: String,
    /** Adresse de base de l'API compatible OpenAI (null pour Claude). */
    val baseUrl: String?,
    /** Ou creer sa cle. */
    val keyPage: String,
    /** Modeles proposes : identifiant et nom affiche. La liste du compte peut etre chargee en plus. */
    val models: List<Pair<String, String>>,
    /** Le fournisseur accepte une image de page dans la conversation, apres le resultat d'un outil. */
    val toolImages: Boolean = true,
) {
    Claude(
        "claude", "Claude (Anthropic)", null, "console.anthropic.com",
        listOf("claude-opus-5-5" to "Claude Opus 5.5", "claude-sonnet-5-5" to "Claude Sonnet 5.5", "claude-haiku-5-5" to "Claude Haiku 5.5"),
    ),
    OpenAi(
        "openai", "ChatGPT (OpenAI)", "https://api.openai.com/v1/", "platform.openai.com/api-keys",
        listOf("gpt-5" to "GPT-5", "gpt-5-mini" to "GPT-5 mini"),
    ),
    Gemini(
        "gemini", "Gemini (Google)", "https://generativelanguage.googleapis.com/v1beta/openai/", "aistudio.google.com/apikey",
        listOf("gemini-pro-latest" to "Gemini Pro", "gemini-flash-latest" to "Gemini Flash"),
    ),
    Mistral(
        "mistral", "Mistral (Le Chat)", "https://api.mistral.ai/v1/", "console.mistral.ai/api-keys",
        listOf("mistral-large-latest" to "Mistral Large", "mistral-medium-latest" to "Mistral Medium", "mistral-small-latest" to "Mistral Small"),
        toolImages = false,
    ),
    Grok(
        "grok", "Grok (xAI)", "https://api.x.ai/v1/", "console.x.ai",
        listOf("grok-4" to "Grok 4", "grok-3-mini" to "Grok 3 mini"),
    );

    val defaultModel: String get() = models.first().first

    companion object {
        fun of(id: String?): AiProvider = entries.firstOrNull { it.id == id } ?: Claude
    }
}

object AssistantModels {
    const val DEFAULT = "claude-opus-5-5"

    /** Identifiant, nom affiche, description courte (traduite). */
    val choices = listOf(
        Triple("claude-opus-5-5", "Claude Opus 5.5", Str.ModelOpusDesc),
        Triple("claude-sonnet-5-5", "Claude Sonnet 5.5", Str.ModelSonnetDesc),
        Triple("claude-haiku-5-5", "Claude Haiku 5.5", Str.ModelHaikuDesc),
    )

    fun label(id: String) = choices.firstOrNull { it.first == id }?.second
        ?: AiProvider.entries.firstNotNullOfOrNull { p -> p.models.firstOrNull { it.first == id }?.second } ?: id
}

/** Un element de la conversation affichee. */
sealed interface ChatItem {
    data class User(val text: String) : ChatItem
    data class Assistant(val text: String) : ChatItem

    /** Une action de l'assistant sur le document (« Modifie la ligne 3 de la page 1 »). */
    data class Action(val label: String, val ok: Boolean? = null, val detail: String? = null) : ChatItem
    data class Error(val text: String) : ChatItem
}

/** Description d'un outil, en JSON Schema simplifie (types JSON et descriptions). */
class ToolSpec(
    val name: String,
    val description: String,
    /** Nom du parametre -> schema JSON (ex. mapOf("type" to "integer", "description" to "...")). */
    val properties: Map<String, Map<String, Any>>,
    val required: List<String>,
)

/** Resultat d'un outil, renvoye a Claude. */
sealed interface ToolOutput {
    data class Text(val text: String, val isError: Boolean = false) : ToolOutput

    /** Une image (JPEG) de la page, avec une courte legende. */
    class Image(val jpeg: ByteArray, val caption: String) : ToolOutput
}

/** Les outils mis a disposition de Claude, et ce qu'il doit savoir. */
interface AssistantToolbox {
    val systemPrompt: String
    val specs: List<ToolSpec>

    /** Libelle lisible d'un appel d'outil, pour la conversation. */
    fun label(name: String, input: Map<String, Any?>): String

    /** Execute l'outil. Ne leve pas d'exception : les erreurs deviennent ToolOutput.Text(isError = true). */
    suspend fun run(name: String, input: Map<String, Any?>): ToolOutput
}

/** La partie qui parle a l'API Claude (fournie par la plateforme, avec le SDK officiel). */
interface AssistantEngine {
    /**
     * Envoie [userText] puis laisse Claude travailler (outils compris) jusqu'a sa reponse finale.
     * Chaque etape est signalee par [onItem].
     */
    suspend fun send(userText: String, settings: AssistantSettings, toolbox: AssistantToolbox, onItem: (ChatItem) -> Unit)

    /** Oublie la conversation en cours. */
    fun reset()

    /**
     * Traduit chaque texte de [texts] en [language] (nom anglais de la langue), hors conversation.
     * Une traduction par texte, dans le meme ordre ; un texte deja dans cette langue revient tel quel.
     */
    suspend fun translate(texts: List<String>, language: String, settings: AssistantSettings): List<String> =
        throw UnsupportedOperationException("Traduction indisponible")

    /**
     * Censure : les informations des sortes [kinds] (noms anglais : person, company, address…) que
     * Claude trouve dans [text], recopiees exactement. Paires (sorte, texte).
     */
    suspend fun findSensitive(text: String, kinds: List<String>, settings: AssistantSettings): List<Pair<String, String>> =
        throw UnsupportedOperationException("Censure par l'IA indisponible")

    /**
     * « Ce que je dois faire » : la reponse brute de Claude a [instructions] pour le texte [text]
     * (format de lignes lu par LetterTasks.parseAnswer).
     */
    suspend fun digest(text: String, instructions: String, settings: AssistantSettings): String =
        throw UnsupportedOperationException("Resume indisponible")

    /**
     * Lit une image de page ([jpeg]) avec le modele choisi : la reponse brute a [instructions]
     * (par exemple le Markdown d'une page scannee, formules en LaTeX comprises).
     */
    suspend fun readImage(jpeg: ByteArray, instructions: String, settings: AssistantSettings): String =
        throw UnsupportedOperationException("Lecture d'image indisponible")

    /** Les modeles du compte (pour la cle de [settings]) ; vide si la liste n'est pas disponible. */
    suspend fun models(settings: AssistantSettings): List<String> = emptyList()
}

/** Consignes et lecture des reponses, les memes pour toutes les IA. */
object AssistantPrompts {
    /** Paquets d'environ 6000 caracteres : une reponse ne doit jamais etre coupee. */
    fun batches(texts: List<String>): List<List<String>> {
        val out = ArrayList<List<String>>()
        var start = 0
        while (start < texts.size) {
            var end = start
            var chars = 0
            while (end < texts.size && (end == start || chars + texts[end].length <= 6000)) {
                chars += texts[end].length
                end++
            }
            out.add(texts.subList(start, end))
            start = end
        }
        return out
    }

    fun translateSystem(language: String) =
        "You translate documents. The user sends the paragraphs of one PDF page, each in <p id=\"N\">...</p>. " +
            "Translate every paragraph into " + language + ". Answer with the same <p id=\"N\">...</p> elements, in the same order, " +
            "one translation per paragraph, and nothing else. Keep the meaning, the tone and the register of the original. " +
            "Keep names, brands, numbers, amounts, dates, codes, e-mail and web addresses exactly as they are. " +
            "A paragraph that is already in " + language + ", or that has nothing to translate, is returned unchanged. " +
            "Escape <, > and & as &lt;, &gt; and &amp;."

    fun translateInput(texts: List<String>) = buildString {
        texts.forEachIndexed { i, t -> append("<p id=\"").append(i + 1).append("\">").append(escapeXml(t)).append("</p>\n") }
    }

    fun parseTranslation(answer: String, texts: List<String>): List<String> {
        val found = HashMap<Int, String>()
        for (m in Regex("<p id=\"(\\d+)\">(.*?)</p>", RegexOption.DOT_MATCHES_ALL).findAll(answer)) {
            found[m.groupValues[1].toInt()] = unescapeXml(m.groupValues[2]).trim()
        }
        return texts.mapIndexed { i, t -> found[i + 1]?.takeIf { it.isNotBlank() } ?: t }
    }

    fun sensitiveSystem(kinds: List<String>) =
        "You find personal and confidential information in the text of a document, so that it can be redacted. " +
            "Answer with one item per line, as: KIND, a tab, then the item copied exactly as it appears in the text. " +
            "KIND is one of: " + kinds.joinToString(", ") + ". Only report items of these kinds. " +
            "Report every occurrence form once (the same name written differently counts twice). " +
            "If there is nothing, answer NONE. No other text."

    fun parseSensitive(answer: String, kinds: List<String>): List<Pair<String, String>> =
        answer.lines().mapNotNull { line ->
            val parts = line.split('\t', limit = 2)
            if (parts.size != 2) return@mapNotNull null
            val kind = parts[0].trim().lowercase()
            val item = parts[1].trim()
            if (kind in kinds && item.length >= 2) kind to item else null
        }

    private fun escapeXml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun unescapeXml(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&")
}
