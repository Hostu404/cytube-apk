package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a link the app finds in chat text ends (ChatHtml.trimLinkEnd). */
class ChatLinkEndsTest {

    private fun links(html: String): List<String> {
        val text = ChatHtml.render(raw = html, greentext = false, linkColor = Color.Unspecified, showImages = true).text
        return text.getStringAnnotations(ChatHtml.LINK_TAG, 0, text.length).map { it.item }
    }

    @Test fun aBracketClosingOneInTheAddressStays() {
        assertEquals(listOf("https://en.wikipedia.org/wiki/Mercury_(planet)"), links("see https://en.wikipedia.org/wiki/Mercury_(planet)"))
        assertEquals("https://en.wikipedia.org/wiki/Mercury_(planet)", ChatHtml.trimLinkEnd("https://en.wikipedia.org/wiki/Mercury_(planet)."))
        assertEquals("https://example.com/list[1]", ChatHtml.trimLinkEnd("https://example.com/list[1]"))
    }

    @Test fun oneClosingNothingInTheAddressGoes() {
        assertEquals(listOf("https://example.com/a"), links("(see https://example.com/a)"))
        assertEquals("https://example.com/a", ChatHtml.trimLinkEnd("https://example.com/a)."))
        assertEquals("https://en.wikipedia.org/wiki/Mercury_(planet)", ChatHtml.trimLinkEnd("https://en.wikipedia.org/wiki/Mercury_(planet))"))
        assertEquals("https://example.com/a", ChatHtml.trimLinkEnd("https://example.com/a]"))
    }

    @Test fun otherPunctuationAtTheEndStillGoes() {
        assertEquals("https://example.com/a", ChatHtml.trimLinkEnd("https://example.com/a.,!?;:"))
        assertEquals("https://example.com/a?b=1", ChatHtml.trimLinkEnd("https://example.com/a?b=1"))
        assertEquals(listOf("https://example.com/a"), links("look: https://example.com/a!"))
    }
}
