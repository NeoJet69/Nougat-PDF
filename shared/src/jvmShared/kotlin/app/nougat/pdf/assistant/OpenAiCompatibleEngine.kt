package app.nougat.pdf.assistant

import app.nougat.pdf.i18n.Str
import app.nougat.pdf.i18n.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * ChatGPT, Gemini, Mistral et Grok : les quatre acceptent l'API « chat completions » d'OpenAI,
 * avec outils. Chaque utilisateur met SA cle ; la requete part directement de l'appareil vers le
 * fournisseur choisi, sans passer par un serveur de Nougat.
 */
class OpenAiCompatibleEngine internal constructor(
    /** Pour les tests : une autre adresse que celle du fournisseur. */
    private val baseUrlOverride: String?,
) : AssistantEngine {
    constructor() : this(null)

    /** La conversation, au format de l'API (sans les consignes, ajoutees a chaque appel). */
    private val history = ArrayList<Map<String, Any?>>()

    override fun reset() {
        history.clear()
    }

    override suspend fun send(userText: String, settings: AssistantSettings, toolbox: AssistantToolbox, onItem: (ChatItem) -> Unit) {
        val tools = toolbox.specs.map(::toTool)
        val turnStart = history.size
        history.add(mapOf("role" to "user", "content" to userText))
        try {
            repeat(MAX_STEPS) {
                val body = mapOf(
                    "model" to settings.model,
                    "messages" to listOf(mapOf("role" to "system", "content" to toolbox.systemPrompt)) + history,
                    "tools" to tools,
                )
                val choice = firstChoice(post(settings, "chat/completions", body))
                @Suppress("UNCHECKED_CAST")
                val message = choice["message"] as? Map<String, Any?> ?: emptyMap()
                val text = contentText(message["content"])
                @Suppress("UNCHECKED_CAST")
                val calls = (message["tool_calls"] as? List<Map<String, Any?>>).orEmpty()
                // La reponse repart telle quelle (texte et appels d'outils) dans l'historique.
                history.add(
                    buildMap {
                        put("role", "assistant")
                        put("content", text.ifEmpty { null })
                        if (calls.isNotEmpty()) put("tool_calls", calls)
                    },
                )
                if (text.isNotBlank()) onItem(ChatItem.Assistant(text.trim()))
                when (choice["finish_reason"]) {
                    "content_filter" -> {
                        onItem(ChatItem.Error(tr(Str.ClaudeRefused)))
                        return
                    }
                    "length" -> if (calls.isEmpty()) {
                        onItem(ChatItem.Error(tr(Str.ReplyTooLong)))
                        return
                    }
                }
                if (calls.isEmpty()) return

                // Chaque appel recoit son resultat ; les images de page suivent dans un message a part.
                val images = ArrayList<Map<String, Any?>>()
                for (call in calls) {
                    @Suppress("UNCHECKED_CAST")
                    val fn = call["function"] as? Map<String, Any?> ?: emptyMap()
                    val name = fn["name"] as? String ?: ""
                    val input = argumentsOf(fn["arguments"])
                    val output = toolbox.run(name, input)
                    val failed = output is ToolOutput.Text && output.isError
                    onItem(ChatItem.Action(toolbox.label(name, input), ok = !failed, detail = (output as? ToolOutput.Text)?.text?.takeIf { failed }))
                    val content = when (output) {
                        is ToolOutput.Text -> if (output.isError) "Error: ${output.text}" else output.text
                        is ToolOutput.Image -> if (settings.provider.toolImages) {
                            images.add(mapOf("type" to "text", "text" to output.caption))
                            images.add(mapOf("type" to "image_url", "image_url" to mapOf("url" to "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(output.jpeg))))
                            output.caption + " (the image is in the next message)"
                        } else {
                            output.caption + " (images are not available here: read the text of the page instead)"
                        }
                    }
                    history.add(mapOf("role" to "tool", "tool_call_id" to call["id"], "content" to content))
                }
                if (images.isNotEmpty()) history.add(mapOf("role" to "user", "content" to images))
            }
            onItem(ChatItem.Error(tr(Str.TooManySteps, MAX_STEPS)))
        } catch (e: CancellationException) {
            dropTurn(turnStart)
            throw e
        } catch (e: Throwable) {
            dropTurn(turnStart)
            throw e
        }
    }

    override suspend fun translate(texts: List<String>, language: String, settings: AssistantSettings): List<String> =
        AssistantPrompts.batches(texts).flatMap { batch ->
            AssistantPrompts.parseTranslation(complete(settings, AssistantPrompts.translateSystem(language), AssistantPrompts.translateInput(batch)), batch)
        }

    override suspend fun findSensitive(text: String, kinds: List<String>, settings: AssistantSettings): List<Pair<String, String>> {
        if (text.isBlank() || kinds.isEmpty()) return emptyList()
        return AssistantPrompts.parseSensitive(complete(settings, AssistantPrompts.sensitiveSystem(kinds), text.take(30_000)), kinds)
    }

    override suspend fun digest(text: String, instructions: String, settings: AssistantSettings): String =
        complete(settings, instructions, text)

    override suspend fun readImage(jpeg: ByteArray, instructions: String, settings: AssistantSettings): String {
        val image = mapOf("type" to "image_url", "image_url" to mapOf("url" to "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg)))
        val body = mapOf(
            "model" to settings.model,
            "messages" to listOf(mapOf("role" to "user", "content" to listOf(image, mapOf("type" to "text", "text" to instructions)))),
        )
        val choice = firstChoice(post(settings, "chat/completions", body))
        if (choice["finish_reason"] == "content_filter") throw IllegalStateException(tr(Str.ClaudeRefused))
        @Suppress("UNCHECKED_CAST")
        return contentText((choice["message"] as? Map<String, Any?>)?.get("content"))
    }

    override suspend fun models(settings: AssistantSettings): List<String> {
        val answer = request(settings, "models", null)
        @Suppress("UNCHECKED_CAST")
        val data = (answer as? Map<String, Any?>)?.get("data") as? List<Map<String, Any?>> ?: return emptyList()
        // Gemini renvoie « models/gemini-... » : l'API compatible attend le nom sans le prefixe.
        return data.mapNotNull { (it["id"] as? String)?.removePrefix("models/") }.filter(::isChatModel).sorted()
    }

    /** Une question sans outils ni historique : la reponse en texte. */
    private suspend fun complete(settings: AssistantSettings, system: String, user: String): String {
        val body = mapOf(
            "model" to settings.model,
            "messages" to listOf(mapOf("role" to "system", "content" to system), mapOf("role" to "user", "content" to user)),
        )
        val choice = firstChoice(post(settings, "chat/completions", body))
        if (choice["finish_reason"] == "content_filter") throw IllegalStateException(tr(Str.ClaudeRefused))
        @Suppress("UNCHECKED_CAST")
        return contentText((choice["message"] as? Map<String, Any?>)?.get("content"))
    }

    private suspend fun post(settings: AssistantSettings, path: String, body: Any): Any? = request(settings, path, body)

    private suspend fun request(settings: AssistantSettings, path: String, body: Any?): Any? = withContext(Dispatchers.IO) {
        val base = baseUrlOverride ?: settings.provider.baseUrl ?: throw IllegalStateException(tr(Str.ErrApiKey))
        val connection = try {
            (URL(base + path).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 180_000
                setRequestProperty("Authorization", "Bearer " + settings.apiKey)
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    requestMethod = "POST"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    outputStream.use { it.write(MiniJson.write(body).toByteArray(Charsets.UTF_8)) }
                }
            }
        } catch (e: IOException) {
            throw IllegalStateException(tr(Str.ErrNoConnection), e)
        }
        try {
            val code = try {
                connection.responseCode
            } catch (e: IOException) {
                throw IllegalStateException(tr(Str.ErrNoConnection), e)
            }
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            if (code !in 200..299) throw IllegalStateException(friendlyError(code, errorMessage(text)))
            runCatching { MiniJson.parse(text) }.getOrElse { throw IllegalStateException(tr(Str.ErrApi, code, text.take(200)), it) }
        } finally {
            connection.disconnect()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun firstChoice(answer: Any?): Map<String, Any?> =
        ((answer as? Map<String, Any?>)?.get("choices") as? List<Map<String, Any?>>)?.firstOrNull()
            ?: throw IllegalStateException(tr(Str.UnknownError))

    /** Le texte d'une reponse : une chaine, ou une liste de morceaux { type: text, text }. */
    private fun contentText(content: Any?): String = when (content) {
        is String -> content
        is List<*> -> content.joinToString("") { part -> ((part as? Map<*, *>)?.get("text") as? String).orEmpty() }
        else -> ""
    }

    @Suppress("UNCHECKED_CAST")
    private fun argumentsOf(arguments: Any?): Map<String, Any?> = when (arguments) {
        is Map<*, *> -> arguments as Map<String, Any?>
        is String -> runCatching { MiniJson.parse(arguments.ifBlank { "{}" }) as? Map<String, Any?> }.getOrNull() ?: emptyMap()
        else -> emptyMap()
    }

    private fun toTool(spec: ToolSpec): Map<String, Any?> = mapOf(
        "type" to "function",
        "function" to mapOf(
            "name" to spec.name,
            "description" to spec.description,
            "parameters" to mapOf("type" to "object", "properties" to spec.properties, "required" to spec.required),
        ),
    )

    private fun errorMessage(text: String): String? {
        val parsed = runCatching { MiniJson.parse(text) }.getOrNull()
        val error = when (parsed) {
            is Map<*, *> -> parsed["error"] ?: parsed["message"] ?: parsed["detail"]
            is List<*> -> (parsed.firstOrNull() as? Map<*, *>)?.get("error")
            else -> null
        }
        return when (error) {
            is Map<*, *> -> error["message"] as? String
            is String -> error
            else -> text.take(200).ifBlank { null }
        }
    }

    private fun friendlyError(code: Int, message: String?): String = when (code) {
        401 -> tr(Str.ErrApiKey)
        403 -> tr(Str.ErrNoModelAccess)
        404 -> tr(Str.ErrModelNotFound)
        429 -> tr(Str.ErrRateLimit)
        400, 422 -> if (message != null && message.contains("api key", ignoreCase = true)) tr(Str.ErrApiKey) else tr(Str.ErrBadRequest, message)
        in 500..599 -> tr(Str.ErrOverloaded)
        else -> tr(Str.ErrApi, code, message)
    }

    /** Un echange interrompu ne doit pas laisser d'appel d'outil sans reponse dans l'historique. */
    private fun dropTurn(turnStart: Int) {
        while (history.size > turnStart) history.removeAt(history.lastIndex)
    }

    private companion object {
        const val MAX_STEPS = 30

        /** Les modeles qui ne discutent pas (images, voix, vecteurs, moderation) sont caches. */
        fun isChatModel(id: String): Boolean {
            val l = id.lowercase()
            return listOf("embed", "tts", "whisper", "dall-e", "image", "audio", "moderation", "transcribe", "realtime", "search", "ocr", "veo", "imagen")
                .none { it in l }
        }
    }
}

/** Claude par le SDK d'Anthropic, les autres par l'API compatible OpenAI, selon le fournisseur choisi. */
class MultiAssistantEngine(
    private val claude: AssistantEngine = ClaudeAssistantEngine(),
    private val others: AssistantEngine = OpenAiCompatibleEngine(),
) : AssistantEngine {
    private fun pick(settings: AssistantSettings) = if (settings.provider == AiProvider.Claude) claude else others

    override suspend fun send(userText: String, settings: AssistantSettings, toolbox: AssistantToolbox, onItem: (ChatItem) -> Unit) =
        pick(settings).send(userText, settings, toolbox, onItem)

    override fun reset() {
        claude.reset()
        others.reset()
    }

    override suspend fun translate(texts: List<String>, language: String, settings: AssistantSettings) = pick(settings).translate(texts, language, settings)

    override suspend fun findSensitive(text: String, kinds: List<String>, settings: AssistantSettings) = pick(settings).findSensitive(text, kinds, settings)

    override suspend fun digest(text: String, instructions: String, settings: AssistantSettings) = pick(settings).digest(text, instructions, settings)
    override suspend fun readImage(jpeg: ByteArray, instructions: String, settings: AssistantSettings) = pick(settings).readImage(jpeg, instructions, settings)

    override suspend fun models(settings: AssistantSettings) = pick(settings).models(settings)
}
