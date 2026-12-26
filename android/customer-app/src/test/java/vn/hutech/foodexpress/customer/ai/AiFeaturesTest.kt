package vn.hutech.foodexpress.customer.ai

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hutech.foodexpress.customer.profile.validateProfile

class AiFeaturesTest {
    private val gson = Gson()
    private fun fixture(name: String) = requireNotNull(javaClass.getResource("/fixtures/$name.json")).readText()

    @Test
    fun markdownBoldItalicAndBullets() {
        val spans = parseChatMarkdown("Gợi ý:\n- **Cơm tấm** (35.000đ) tại *Mộc Quán*")
        assertEquals("Gợi ý:\n• ", spans[0].text)
        assertEquals(MarkdownSpan("Cơm tấm", bold = true), spans[1])
        assertEquals(" (35.000đ) tại ", spans[2].text)
        assertEquals(MarkdownSpan("Mộc Quán", italic = true), spans[3])
    }

    @Test
    fun plainTextStaysAsIs() {
        assertEquals(listOf(MarkdownSpan("Xin chào bạn")), parseChatMarkdown("Xin chào bạn"))
        assertEquals("a*b", parseChatMarkdown("a*b").joinToString("") { it.text })
    }

    @Test
    fun recommendationsFixtureParses() {
        val response = gson.fromJson(fixture("recommendations"), RecommendationResponse::class.java)
        val items = response.items.orEmpty()
        assertTrue(items.isNotEmpty())
        assertTrue(items.all { it.id > 0 && it.restaurantId > 0 && it.price > 0 })
    }

    @Test
    fun chatFixtureParsesReplyAndSuggestions() {
        val response = gson.fromJson(fixture("chat"), ChatResponse::class.java)
        assertTrue(response.reply.contains("**"))
        assertTrue(response.suggestedItems.orEmpty().isNotEmpty())
        assertTrue(response.suggestedItems.orEmpty().all { it.restaurantId > 0 && it.itemName.isNotBlank() })
        assertTrue(response.conversationId != null)
    }

    @Test
    fun profileValidation() {
        assertEquals(setOf("fullName", "email"), validateProfile(" ", "sai-email").keys)
        assertTrue(validateProfile("Khách Demo", "").isEmpty())
        assertTrue(validateProfile("Khách Demo", "khach@demo.test").isEmpty())
    }
}
