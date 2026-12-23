package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.EmoteSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** More of how channels style chat text (their own rules, as written):
 *  letter spacing, small capitals, letter case, typefaces, and the kinds of
 *  message CyTube gives a class (a /me action, a poll notice). */
class TextStylingMoreTest {

    private val css = """
        .pokerolltext { color: #9e9d9a!important; font-size: .7em!important; letter-spacing: .09em!important; }
        .rond { font-size: 150%; color: rgb(230, 219, 173); font-style: italic; letter-spacing: 2px; text-shadow: 0px 0px 0px rgb(255, 156, 156), 1px 0px 0px rgb(255, 246, 224); }
        .qe_blame { float: right; font-family: Monospace; padding-right: 10px; }
        .shout { font-weight: bold; font-family: 'Project Paintball'; }
        .cursivey { font-family: "Comic Sans MS", cursive, sans-serif; }
        .caps { font-variant: petite-caps; }
        .flashy { color: hsla(0,0%,0%,.9); text-align: center; text-transform: uppercase; font: normal 1em Varela Round,sans-serif; }
        .cap { text-transform: capitalize; }
        .poll-notify { color: #007bff; font-weight: 600; font-size: 12pt; line-height: 1.35; }
        .action { font-weight: bold; font-style: italic; color: #5f5; }
    """
    private val effects = ChannelStyle.parse(css).effects.withTextLooks(ChannelStyle.parse(css).effects.textLooks, styled = true)
    private val looks = effects.textLooks

    private fun render(html: String) = ChatHtml.render(
        raw = html, greentext = false, linkColor = Color.Unspecified, showImages = false,
        emotes = EmoteSet.EMPTY.withEffects(effects)
    ).text

    @Test fun lettersSpacedOutAndSmallCapitals() {
        assertEquals(0.09f, looks.getValue("pokerolltext").letterSpacingEm!!, 0.001f)
        val rond = looks.getValue("rond")
        assertEquals(0.125f, rond.letterSpacingEm!!, 0.001f)
        assertEquals(true, rond.italic)
        assertEquals(true, looks.getValue("caps").smallCaps)
        val spaced = render("<span class=\"pokerolltext\">rolled</span>")
        assertTrue(spaced.spanStyles.any { it.item.letterSpacing == 0.09f.em })
        assertTrue(render("<span class=\"caps\">Name</span>").spanStyles.any { it.item.fontFeatureSettings == "smcp" })
    }

    @Test fun typefacesEveryPhoneHas() {
        assertEquals("monospace", looks.getValue("qe_blame").fontFamily)
        assertEquals("cursive", looks.getValue("cursivey").fontFamily)
        // A font the page would download isn't, and changes nothing.
        assertNull(looks.getValue("shout").fontFamily)
        assertEquals("sans-serif", looks.getValue("flashy").fontFamily)
        assertTrue(render("<span class=\"qe_blame\">x</span>").spanStyles.any { it.item.fontFamily == FontFamily.Monospace })
    }

    @Test fun lettersInTheChannelsCase() {
        assertEquals("upper", looks.getValue("flashy").textCase)
        assertEquals("HELLO THERE", render("<span class=\"flashy\">hello there</span>").text)
        assertEquals("Hello World, It's Me", render("<span class=\"cap\">hello world, it's me</span>").text)
        // Not an address, whose case can matter.
        assertEquals("see https://example.com/AbC", render("<span class=\"flashy\">see https://example.com/AbC</span>").text)
    }

    @Test fun kindsOfMessage() {
        val action = ChatHtml.kindLookOf(effects, "action")!!
        assertEquals(0xFF55FF55.toInt(), action.color)
        assertEquals(true, action.bold)
        assertEquals(true, action.italic)
        assertEquals(0xFF007BFF.toInt(), ChatHtml.kindLookOf(effects, "poll-notify")!!.color)
        assertNull(ChatHtml.kindLookOf(effects, "greentext"))
        assertNull(ChatHtml.kindLookOf(effects, null))
        assertNull(ChatHtml.kindLookOf(effects, "drink"))
    }

    @Test fun aWholeMessagesSizeIsAgainstChats() {
        val chat = TextStyle(fontSize = 15.sp, lineHeight = 21.sp)
        // 12pt is 16px, and the page's chat 14.
        val notice = ChatHtml.styleOf(ChatHtml.kindLookOf(effects, "poll-notify")!!, chat)
        assertTrue(notice.fontSize.isSp && notice.lineHeight.isSp)
        assertEquals(15f * 16f / 14f, notice.fontSize.value, 0.01f)
        assertEquals(21f * 16f / 14f, notice.lineHeight.value, 0.01f)
        // One with no size of its own is in chat's.
        val action = ChatHtml.styleOf(ChatHtml.kindLookOf(effects, "action")!!, chat)
        assertEquals(chat.fontSize, action.fontSize)
        assertEquals(chat.lineHeight, action.lineHeight)
        assertEquals(FontStyle.Italic, action.fontStyle)
    }
}
