package dev.past.jetbrains

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CreditLinksTest {
    private fun data(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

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
}
