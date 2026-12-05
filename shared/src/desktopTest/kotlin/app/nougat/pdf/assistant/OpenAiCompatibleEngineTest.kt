package app.nougat.pdf.assistant

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** Un faux fournisseur d'IA : il demande un outil, puis repond en texte. */
class OpenAiCompatibleEngineTest {
    private val bodies = ArrayList<Map<*, *>>()
    private val auth = ArrayList<String?>()
    private var replies = ArrayList<Pair<Int, String>>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { x ->
            auth.add(x.requestHeaders.getFirst("Authorization"))
            val text = x.requestBody.readBytes().toString(Charsets.UTF_8)
            if (text.isNotEmpty()) bodies.add(MiniJson.parse(text) as Map<*, *>)
            val (code, reply) = if (x.requestURI.path.endsWith("/models")) {
                200 to """{"data":[{"id":"models/gemini-flash-latest"},{"id":"text-embedding-004"},{"id":"gpt-5"}]}"""
            } else {
                replies.removeAt(0)
            }
            val bytes = reply.toByteArray()
            x.sendResponseHeaders(code, bytes.size.toLong())
            x.responseBody.use { it.write(bytes) }
        }
        start()
    }
    private val engine = OpenAiCompatibleEngine("http://127.0.0.1:${server.address.port}/v1/")
    private val settings = AssistantSettings("cle-test", "modele-test", AiProvider.OpenAi)

    @AfterTest
    fun stop() = server.stop(0)

    private val toolbox = object : AssistantToolbox {
        val calls = ArrayList<Pair<String, Map<String, Any?>>>()
        override val systemPrompt = "Consignes"
        override val specs = listOf(ToolSpec("read_page", "Lit une page", mapOf("page" to mapOf("type" to "integer", "description" to "Numero")), listOf("page")))
        override fun label(name: String, input: Map<String, Any?>) = "$name ${input["page"]}"
        override suspend fun run(name: String, input: Map<String, Any?>): ToolOutput {
            calls.add(name to input)
            return ToolOutput.Text("Texte de la page")
        }
    }

    @Test
    fun tool_call_then_answer() = runBlocking {
        replies.add(200 to """{"choices":[{"finish_reason":"tool_calls","message":{"role":"assistant","content":null,"tool_calls":[{"id":"c1","type":"function","function":{"name":"read_page","arguments":"{\"page\":2}"}}]}}]}""")
        replies.add(200 to """{"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":"La page 2 parle de prix."}}]}""")
        val items = ArrayList<ChatItem>()
        engine.send("Que dit la page 2 ?", settings, toolbox) { items.add(it) }
        assertEquals(listOf("read_page" to mapOf<String, Any?>("page" to 2L)), toolbox.calls)
        assertEquals(ChatItem.Assistant("La page 2 parle de prix."), items.last())
        assertTrue(items.any { it is ChatItem.Action && it.ok == true })
        assertEquals("Bearer cle-test", auth.first())
        // Le second appel renvoie le resultat de l'outil, lie a son identifiant.
        @Suppress("UNCHECKED_CAST")
        val messages = bodies[1]["messages"] as List<Map<String, Any?>>
        assertEquals(listOf("system", "user", "assistant", "tool"), messages.map { it["role"] })
        assertEquals("c1", messages[3]["tool_call_id"])
        assertEquals("Texte de la page", messages[3]["content"])
        @Suppress("UNCHECKED_CAST")
        val tool = (bodies[0]["tools"] as List<Map<String, Any?>>).first()["function"] as Map<String, Any?>
        assertEquals("read_page", tool["name"])
    }

    @Test
    fun bad_key_gives_a_clear_message() = runBlocking {
        replies.add(401 to """{"error":{"message":"Incorrect API key provided"}}""")
        try {
            engine.digest("texte", "consignes", settings)
            fail("une erreur etait attendue")
        } catch (e: IllegalStateException) {
            assertEquals(app.nougat.pdf.i18n.tr(app.nougat.pdf.i18n.Str.ErrApiKey), e.message)
        }
    }

    @Test
    fun account_models_hide_non_chat_models() = runBlocking {
        assertEquals(listOf("gemini-flash-latest", "gpt-5"), engine.models(settings))
    }

    @Test
    fun translation_reuses_the_shared_prompt() = runBlocking {
        replies.add(200 to """{"choices":[{"finish_reason":"stop","message":{"content":"<p id=\"1\">Hello</p>\n<p id=\"2\">World</p>"}}]}""")
        assertEquals(listOf("Hello", "World"), engine.translate(listOf("Bonjour", "Monde"), "English", settings))
    }
}
