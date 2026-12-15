package dev.past.jetbrains

import com.sun.net.httpserver.HttpServer
import dev.past.jetbrains.junie.JunieState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress

class CreditLinksTest {
    private fun data(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    /** Asks a stand-in on loopback that answers every request with [status] and [body]. */
    private fun recallAnswered(status: Int, body: String): PastApi.Reply {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val config = PastConfig("http://127.0.0.1:${server.address.port}", "past_test_key", "tester", "", true, true, emptyList(), 30)
            return PastApi.recallPage(config, "what did we decide")
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `a refusal for credits names the pages to add credits and start Flex`() {
        val links = PastApi.CreditLinks.of(data("""{"buyCreditsUrl":"https://console.test/usage?credits=buy","startFlexUrl":"https://console.test/settings/billing"}"""))
        val refusal = PastApi.Reply.Refused(402, "out-of-credits", links)
        assertEquals(
            "past.dev is out of credits, so recall is paused. Add credits: https://console.test/usage?credits=buy · Start Flex: https://console.test/settings/billing",
            refusal.outOfCredits("recall"),
        )
    }

    @Test
    fun `a refusal with no links says where to go in words`() {
        assertNull(PastApi.CreditLinks.of(data("""{"creditsLeft":0}""")))
        assertEquals(
            "past.dev is out of credits, so recall is paused. Add credits in the past.dev console, or on Enterprise ask your account manager.",
            PastApi.Reply.Refused(402, "out-of-credits").outOfCredits("recall"),
        )
    }

    @Test
    fun `an address that is not http or https is dropped`() {
        assertNull(PastApi.CreditLinks.of(data("""{"buyCreditsUrl":"javascript:alert(1)","startFlexUrl":"https://a b"}""")))
    }

    @Test
    fun `any other refusal keeps its own wording`() {
        assertNull(PastApi.Reply.Refused(429, "spend-cap-reached").outOfCredits("recall"))
    }

    @Test
    fun `the refusal's body is read into its code and links`() {
        val reply = recallAnswered(
            402,
            """{"code":"out-of-credits","debugMessage":"Out of credits.","data":{"creditsLeft":0,"buyCreditsUrl":"https://console.test/usage?credits=buy","startFlexUrl":"https://console.test/settings/billing"}}""",
        )
        assertEquals(
            PastApi.Reply.Refused(402, "out-of-credits", PastApi.CreditLinks("https://console.test/usage?credits=buy", "https://console.test/settings/billing")),
            reply,
        )
    }

    @Test
    fun `an address longer than 300 characters is dropped`() {
        val kept = "https://console.test/" + "a".repeat(279)
        val dropped = "https://console.test/" + "b".repeat(280)
        val reply = recallAnswered(402, """{"code":"out-of-credits","data":{"buyCreditsUrl":"$kept","startFlexUrl":"$dropped"}}""")
        assertEquals(300, kept.length)
        assertEquals(PastApi.Reply.Refused(402, "out-of-credits", PastApi.CreditLinks(kept, null)), reply)
    }

    @Test
    fun `a send refused for credits reads the same sentence in the Status`() {
        val failure = JunieState.Failure(0, "402", "out-of-credits", PastApi.CreditLinks("https://console.test/usage?credits=buy", null))
        assertEquals(
            "past.dev is out of credits, so sending is paused. Add credits: https://console.test/usage?credits=buy",
            failure.text(),
        )
        assertEquals("429 spend-cap-reached", JunieState.Failure(0, "429", "spend-cap-reached").text())
        assertEquals("unreachable", JunieState.Failure(0, "unreachable", "").text())
    }
}
