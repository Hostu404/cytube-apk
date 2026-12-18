package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.Emote
import com.cytube.mobile.net.EmoteLimit
import com.cytube.mobile.net.EmoteSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** How many emotes a message shows: all of them, unless the channel's own
 *  CSS limits them, as the website shows it. */
class EmoteLimitTest {

    private val names = (1..6).map { "/e$it" }

    private fun render(css: String, raw: String = names.joinToString(" ")): ChatHtml.Rendered {
        val emotes = EmoteSet.from(names.map { Emote(name = it, image = "https://files.example/${it.drop(1)}.png", source = "") })
            .withEffects(ChannelStyle.parse(css).effects)
        return ChatHtml.render(raw = raw, greentext = false, linkColor = Color.Unspecified, showImages = true, emotes = emotes)
    }

    private fun shown(css: String, raw: String = names.joinToString(" ")) =
        render(css, raw).imageUrls.map { it.substringAfterLast('/').removeSuffix(".png") }

    @Test fun everyEmoteWithoutALimit() {
        assertEquals(listOf("e1", "e2", "e3", "e4", "e5", "e6"), shown(""))
    }

    @Test fun theChannelsOwnLimit() {
        val three = listOf("e1", "e2", "e3")
        assertEquals(three, shown(".channel-emote:nth-of-type(n+4) {display: none}"))
        assertEquals(three, shown("#messagebuffer img.channel-emote:nth-of-type(n + 4) {display: none !important}"))
        assertEquals(three, shown(".channel-emote ~ .channel-emote ~ .channel-emote ~ .channel-emote {display: none}"))
        assertEquals(three, shown("img + img + img + img {display: none}"))
        assertEquals(three, shown(".channel-emote:nth-of-type(3) ~ .channel-emote {display: none}"))
        assertEquals(three, shown(".channel-emote:not(:nth-of-type(-n+3)) {display: none}"))
        assertEquals(listOf("e1", "e2", "e3", "e4", "e5"), shown("#chatwrap span img:nth-child(n+6) {display: none}"))
        // The tightest of two.
        assertEquals(listOf("e1", "e2"), shown(".channel-emote:nth-of-type(n+5) {display:none} img:nth-of-type(n+3) {display:none}"))
    }

    @Test fun theRestOfTheMessageStays() {
        val r = render(".channel-emote:nth-of-type(n+3) {display: none}", "/e1 hi /e2 there /e3 /e4")
        assertEquals(listOf("e1", "e2"), r.imageUrls.map { it.substringAfterLast('/').removeSuffix(".png") })
        assertTrue(r.text.text, "hi" in r.text.text && "there" in r.text.text)
        // Nothing left of the hidden ones, not even the space before them.
        assertFalse(r.text.text, r.text.text.endsWith(" "))
    }

    @Test fun rulesThatArentALimitOnChat() {
        val all = listOf("e1", "e2", "e3", "e4", "e5", "e6")
        for (css in listOf(
            ".chat-msg-Bob .channel-emote:nth-of-type(n+2) {display: none}",
            "#emotelistbody .channel-emote:nth-of-type(n+2) {display: none}",
            ".channel-emote:nth-of-type(2n+1) {display: none}",
            ".channel-emote:nth-of-type(n+2) {opacity: 0.5}",
            ".channel-emote:hover {display: none}",
            "[title=\"/e1\"] + .channel-emote {display: none}"
        )) {
            assertTrue(css, ChannelStyle.parse(css).effects.emoteLimits.isEmpty())
        }
        assertEquals(all, shown(".chat-msg-Bob .channel-emote:nth-of-type(n+2) {display: none}"))
        assertEquals(
            listOf(EmoteLimit(emotesOnly = true, counting = EmoteLimit.Counting.FOLLOWING, from = 4)),
            ChannelStyle.parse(".channel-emote~.channel-emote~.channel-emote~.channel-emote {display:none}").effects.emoteLimits
        )
    }

    @Test fun bigOnlyForAFew() {
        assertEquals(3, render("", "/e1 /e2 /e3").soloEmoteCount)
        // More, all shown, at the usual size.
        val many = render("", "/e1 /e2 /e3 /e4 /e5")
        assertEquals(0, many.soloEmoteCount)
        assertEquals(5, many.imageUrls.size)
        // A limit of three on a line of five: the three shown are big.
        assertEquals(3, render(".channel-emote:nth-of-type(n+4) {display: none}", "/e1 /e2 /e3 /e4 /e5").soloEmoteCount)
    }

    @Test fun theLimitTheChannelsScriptSets() {
        val emotes = EmoteSet.from(names.map { Emote(name = it, image = "https://files.example/${it.drop(1)}.png", source = "") })
        fun shownWith(limit: Int?) = ChatHtml.render(
            raw = names.joinToString(" "), greentext = false, linkColor = Color.Unspecified, showImages = true,
            emotes = emotes.withEffects(emotes.effects.withEmotesPerMessage(limit))
        ).imageUrls.size
        assertEquals(6, shownWith(null))
        assertEquals(3, shownWith(3))
        assertEquals(0, shownWith(0))
    }
}
