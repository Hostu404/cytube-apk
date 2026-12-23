package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.SpanStyle
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.TextLook
import com.cytube.mobile.net.colorsOnly
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chat text on TV: the channel's colours, and nothing else of its looks. */
class TvTextColorsTest {

    private val css = """
        .redtext { color: red; font-size: 150%; font-weight: bold; text-shadow: 0 0 5px red }
        .glow { text-shadow: 0 0 5px lime }
        .ghost { color: transparent; text-shadow: 0 0 5px lime }
        .big { font-size: 200%; text-transform: uppercase; letter-spacing: 3px; font-family: monospace }
        .rainbow { animation: rainbow 2s linear infinite }
        @keyframes rainbow { 0% { color: red } 50% { color: blue } 100% { color: red } }
        .late { color: yellow; animation: rainbow 2s linear 5s infinite }
        .blink { color: yellow; animation: blink 1s infinite }
        @keyframes blink { 0% { color: transparent } 100% { color: red } }
        .shake { color: yellow; display: inline-block; animation: shake 1s infinite }
        @keyframes shake { 50% { transform: translateX(5px) } }
        .candy { background: linear-gradient(to right, #ff5555, #55ff55); -webkit-background-clip: text; color: transparent }
        .marker { color: black; background: yellow; text-decoration: underline }
        .greentext { color: #00ff00; font-style: italic }
        .action { color: orange; font-style: italic }
        .shout { background: linear-gradient(to right, #ff5555, #55ff55); -webkit-background-clip: text; color: transparent }
    """

    private val looks = ChannelStyle.parse(css).effects.textLooks
    private val effects = ChannelStyle.parse(css).effects.let { it.withTextLooks(looks.colorsOnly(), styled = true, colorsOnly = true) }
    private val emotes = EmoteSet.EMPTY.withEffects(effects)

    private fun render(html: String, greentext: Boolean = false) = ChatHtml.render(
        raw = html, greentext = greentext, linkColor = Color.Unspecified, showImages = true, emotes = emotes, revealSpoilers = true
    )

    /** The style [html] gives its text. */
    private fun style(html: String, greentext: Boolean = false): SpanStyle = render(html, greentext).text.spanStyles.single().item

    @Test fun aColourAloneIsKept() {
        assertEquals(SpanStyle(color = Color.Red), style("""<span class="redtext">hi</span>"""))
        assertEquals(SpanStyle(color = Color.Black, background = Color.Yellow), style("""<span class="marker">hi</span>"""))
    }

    @Test fun withNoColourInItItsAsUsual() {
        for (name in listOf("glow", "ghost", "big")) {
            assertNull(name, looks.getValue(name).colorsOnly())
            val r = render("""<span class="$name">hi</span>""")
            assertTrue(name, r.text.spanStyles.isEmpty())
            assertEquals("hi", r.text.text)
        }
    }

    @Test fun changingColoursStandStill() {
        assertEquals(SpanStyle(color = Color.Red), style("""<span class="rainbow">hi</span>"""))
        // Before it starts, and where it starts see-through: its own colour.
        assertEquals(SpanStyle(color = Color.Yellow), style("""<span class="late">hi</span>"""))
        assertEquals(SpanStyle(color = Color.Yellow), style("""<span class="blink">hi</span>"""))
        assertTrue(render("""<span class="rainbow">hi</span>""").textFx.isEmpty())
    }

    @Test fun nothingMoves() {
        val r = render("""<span class="shake">hi</span>""")
        assertEquals(SpanStyle(color = Color.Yellow), r.text.spanStyles.single().item)
        assertTrue(r.motions.isEmpty())
        assertNull(r.movingText)
    }

    /** Each letter's colour, as last given: "ff5555 ..." */
    private fun letters(html: String): List<String> = render(html).text.let { text ->
        text.text.indices.map { i ->
            text.spanStyles.lastOrNull { i in it.start until it.end && it.item.color != Color.Unspecified }
                ?.let { "%06x".format(it.item.color.toArgb() and 0xFFFFFF) } ?: "-"
        }
    }

    @Test fun aGradientsLettersHaveAColourEach() {
        // From red to green, a letter at a time, and no brush.
        assertEquals(listOf("d58055", "80d555"), letters("""<span class="candy">hi</span>"""))
        assertEquals(listOf("-", "aaaa55", "-"), letters("""a<span class="candy">b</span>c"""))
        assertTrue(render("""<span class="candy">hi</span>""").text.spanStyles.all { it.item.brush == null && it.item.shadow == null })
        // A colour inside it is still its own.
        assertEquals(
            listOf("e37155", "ff0000", "71e355"),
            letters("""<span class="candy">a<span style="color: #ff0000">b</span>c</span>""")
        )
        // Nothing of the mark is left behind.
        assertTrue(render("""<span class="candy">hi</span>""").text.let { it.getStringAnnotations(0, it.length) }.isEmpty())
    }

    @Test fun aGradientNeverSplitsALetter() {
        // An emoji is two chars, an accent one of its own.
        val spans = render("<span class=\"candy\">a\uD83D\uDE00e\u0301b</span>").text.spanStyles.filter { it.item.color != Color.Unspecified }
        assertEquals(listOf(0 to 1, 1 to 3, 3 to 5, 5 to 6), spans.map { it.start to it.end })
    }

    @Test fun onThePhoneAGradientIsOneBrush() {
        val phone = EmoteSet.EMPTY.withEffects(ChannelStyle.parse(css).effects.withTextLooks(looks, styled = true))
        val text = ChatHtml.render("""<span class="candy">hi</span>""", false, Color.Unspecified, true, phone).text
        assertNotNull(text.spanStyles.single().item.brush)
    }

    @Test fun aStyleWrittenInGivesItsColoursToo() {
        assertEquals(
            SpanStyle(color = Color.Yellow),
            style("""<span style="color: yellow; font-size: 30px; font-weight: bold; text-shadow: 0 0 9px red">hi</span>""")
        )
        assertEquals(SpanStyle(color = Color.Yellow), style("""<font color="yellow">hi</font>"""))
        assertTrue(render("""<span style="font-size: 30px">hi</span>""").text.spanStyles.isEmpty())
    }

    @Test fun whatTagsDoStays() {
        val bold = render("<b>hi</b>").text.spanStyles.single().item
        assertEquals(androidx.compose.ui.text.font.FontWeight.Bold, bold.fontWeight)
    }

    @Test fun greentextAndKindsOfMessage() {
        assertEquals(SpanStyle(color = Color(0xFF00FF00)), style("&gt;hi", greentext = true))
        // The channel's colours, over the website's own look for them.
        assertEquals(TextLook(color = 0xFFFFA500.toInt(), italic = true), ChatHtml.kindLookOf(effects, "action"))
        assertEquals(TextLook(color = 0xFFFF5555.toInt(), bold = true, scale = 24f / 14f), ChatHtml.kindLookOf(effects, "shout"))
    }
}
