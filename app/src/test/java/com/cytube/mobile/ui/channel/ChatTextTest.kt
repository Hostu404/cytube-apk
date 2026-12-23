package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.Emote
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.TextLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chat text as the page shows it: gradients and the colours in them, room for
 *  bigger text, and over the video a gradient in two, its shadows and the text
 *  over them (see ChatText). */
class ChatTextTest {

    private val effects = ChannelStyle.parse(
        """
        .candy { background-image: linear-gradient(90deg, #ff5050, #5080ff); -webkit-background-clip: text; color: transparent }
        .glow { text-shadow: 0 0 10px #ff00ff }
        .filled { background-image: linear-gradient(90deg, #ff5050, #5080ff); -webkit-background-clip: text; -webkit-text-fill-color: transparent }
        .red { color: #ff0000 } .twice { font-size: 200% }
        .rainbow { animation: rainbow 2s infinite } @keyframes rainbow { from { color: #ff8080 } to { color: #80ff80 } }
        """
    ).effects.let { it.withTextLooks(it.textLooks, styled = true) }

    private val dark = Shadow(Color.Black.copy(alpha = 0.95f), blurRadius = 3f)
    private val style = TextStyle(color = Color.White, shadow = dark)

    private fun render(raw: String, linkColor: Color = Color.Unspecified, greentext: Boolean = false): AnnotatedString {
        val emotes = EmoteSet.from(listOf(Emote(name = "/pepe", image = "https://files.example/pepe.png", source = ""))).withEffects(effects)
        return ChatHtml.render(raw = raw, greentext = greentext, linkColor = linkColor, showImages = true, emotes = emotes).text
    }

    /** How the first letter of [word] is drawn in [base]. */
    private fun AnnotatedString.look(word: String, base: TextStyle): SpanStyle {
        val at = text.indexOf(word)
        return spanStyles.filter { at in it.start until it.end }.fold(base.toSpanStyle()) { look, span -> look.merge(span.item) }
    }

    private fun assertUnseen(look: SpanStyle) {
        assertEquals(0f, look.color.alpha, 0f)
        assertEquals(0f, look.shadow!!.color.alpha, 0f)
        assertEquals(Color.Unspecified, look.background)
    }

    private fun assertOwnColour(expected: Color, look: SpanStyle) {
        assertNull(look.brush)
        assertEquals(expected, look.color)
    }

    @Test fun wordsInAGradientKeepTheirOwnColour() {
        val shown = StyledText(render("""plain <span class="candy">one <span class="red">two</span> <b>three</b> /pepe</span> end"""), style).asOnPage()
        assertOwnColour(Color.Red, shown.text.look("two", shown.style))
        for (word in listOf("one", "three")) assertNotNull(word, shown.text.look(word, shown.style).brush)
        for (word in listOf("plain", "end")) assertOwnColour(Color.White, shown.text.look(word, shown.style))
        // So do links, and those keep their line.
        val link = StyledText(render("""<span class="candy">see <a href="https://example.com">here</a> now</span>""", linkColor = Color.Blue), style).asOnPage()
        assertOwnColour(Color.Blue, link.text.look("here", link.style))
        assertEquals(TextDecoration.Underline, link.text.look("here", link.style).textDecoration)
        for (word in listOf("see", "now")) assertNotNull(word, link.text.look(word, link.style).brush)
        // A gradient in a gradient is over it, as before.
        val two = StyledText(render("""<span class="candy">out <span class="filled">in</span></span>"""), style).asOnPage()
        assertTrue((two.text.look("in", two.style).brush as TextGradient).overAll)
    }

    /** A see-through fill goes before any colour: those words are in it too. */
    @Test fun aGradientThatIsOverEveryColourInIt() {
        val filled = StyledText(render("""<span class="filled">one <span class="red">two</span> <a href="https://example.com">here</a></span>""", linkColor = Color.Blue), style)
        assertSame(filled, filled.asOnPage())
        for (word in listOf("one", "two", "here")) assertNotNull(word, filled.text.look(word, style).brush)
    }

    @Test fun aWholeMessagesGradient() {
        val candy = ChatHtml.styleOf(effects.textLooks.getValue("candy"), style)
        assertNotNull(candy.brush)
        val shown = StyledText(render("""one <span class="red">two</span> <span class="spoiler">hidden</span> three"""), candy).asOnPage()
        assertOwnColour(Color.Red, shown.text.look("two", shown.style))
        assertOwnColour(Color.Transparent, shown.text.look("hidden", shown.style))
        for (word in listOf("one", "three")) assertEquals(candy.brush, shown.text.look(word, shown.style).brush)
        // Greentext has one, and so has a kind of message with a colour.
        val green = StyledText(render("&gt;implying", greentext = true), candy).asOnPage()
        assertOwnColour(Color(0xFF789922), green.text.look("implying", green.style))
        assertNull(ChatHtml.styleOf(TextLook(color = 0xFFFF0000.toInt()), candy).brush)
        // Nothing in it with a colour: just as it was.
        val plain = StyledText(render("one <b>two</b>"), candy)
        assertSame(plain, plain.asOnPage())
    }

    /** A colour that changes shows in a gradient, not over one. */
    @Test fun aChangingColourAndAGradient() {
        fun shown(raw: String) = StyledText(ChatHtml.styleTagged(render(raw), ChatHtml.TEXT_FX_TAG) { SpanStyle(color = Color.Green) }, style).asOnPage()
        val inside = shown("""<span class="candy">one <span class="rainbow">two</span></span>""")
        assertOwnColour(Color.Green, inside.text.look("two", inside.style))
        assertNotNull(inside.text.look("one", inside.style).brush)
        val around = shown("""<span class="rainbow">one <span class="candy">two</span></span>""")
        assertOwnColour(Color.Green, around.text.look("one", around.style))
        assertNotNull(around.text.look("two", around.style).brush)
    }

    @Test fun biggerTextGetsRoom() {
        val base = style.copy(fontSize = 14.sp, lineHeight = 20.sp)
        fun shown(raw: String, wraps: Boolean = true) = StyledText(render(raw), base).asOnPage(wraps)
        val part = shown("""small <span class="twice">big words</span> small""")
        assertEquals(LineHeightStyle.Mode.PerLine, part.style.lineHeightStyle!!.mode)
        // Only as much as its own lines need; the others are as they were.
        assertEquals(20.sp, part.style.lineHeight)
        assertEquals(40.sp, shown("""<span class="twice">big words</span>""").style.lineHeight)
        // A heading's lines are close together on the page too.
        assertEquals(20.sp, shown("<h1>big words</h1>").style.lineHeight)
        // Every word starts anew, so that one after a big one isn't as tall. An
        // emote is no word, and what's on a background is one with it.
        val words = shown("""<span class="twice">big <span class="spoiler">hidden ones</span></span> small words /pepe""").text
        val starts = words.spanStyles.filter { it.item == SpanStyle(fontSize = 1.em) }.map { words.text.substring(it.start, it.end) }
        assertEquals(listOf("big ", "small ", "words "), starts)
        // Moving text in a box taller than a line needs it too.
        val moving = StyledText(render("plain"), base).asOnPage(tallBox = true)
        assertEquals(LineHeightStyle.Mode.PerLine, moving.style.lineHeightStyle!!.mode)
        assertEquals(20.sp, moving.style.lineHeight)
        // Nothing bigger, or all on one line whatever it is: just as it was.
        for (text in listOf(render("""<span class="red">red</span> <small>small</small>"""), render("plain"))) {
            StyledText(text, base).let { assertSame(it, it.asOnPage()) }
        }
        StyledText(render("""<span class="twice">big</span>"""), base).let { assertSame(it, it.asOnPage(wraps = false)) }
    }

    @Test fun textWithoutAGradientIsLeftAlone() {
        assertNull(splitGradients(render("""plain <span class="glow">glow</span> <span class="spoiler">hidden</span>"""), style))
    }

    @Test fun onlyTheGradientsShadowIsDrawnApart() {
        val text = render("""plain <span class="candy">candy /pepe</span> end""")
        val split = splitGradients(text, style)!!
        // The same letters and pictures, so in the same places.
        assertEquals(text.text, split.shadows.text)
        assertEquals(text.text, split.text.text)
        assertEquals(text.getStringAnnotations(0, text.length), split.shadows.getStringAnnotations(0, text.length))
        // The gradient as it was, but for the shadow.
        val candy = split.text.look("candy", style)
        assertEquals(text.look("candy", style).brush, candy.brush)
        assertNotNull(candy.brush)
        assertEquals(0f, candy.shadow!!.color.alpha, 0f)
        // Which is under it, of letters there but not to be seen.
        val under = split.shadows.look("candy", split.shadowStyle)
        assertNull(under.brush)
        assertEquals(dark, under.shadow)
        assertEquals(1f / 255f, under.color.alpha, 0.0001f)
        // The rest as it was, and not drawn twice.
        for (word in listOf("plain", "end")) {
            assertEquals(text.look(word, style), split.text.look(word, style))
            assertUnseen(split.shadows.look(word, split.shadowStyle))
        }
    }

    @Test fun aGradientInTheStyleIsOverAllOfIt() {
        val all = style.copy(brush = Brush.linearGradient(listOf(Color.Red, Color.Blue)))
        val split = splitGradients(render("plain"), all)!!
        assertEquals(all.brush, split.text.look("plain", all).brush)
        assertEquals(0f, split.text.look("plain", all).shadow!!.color.alpha, 0f)
        assertNull(split.shadows.look("plain", split.shadowStyle).brush)
        assertEquals(dark, split.shadows.look("plain", split.shadowStyle).shadow)
    }

    @Test fun aHiddenSpoilersLettersStayHidden() {
        val text = render("""<span class="candy">some <span class="spoiler">hidden</span> here</span>""")
        val split = splitGradients(text, style)!!
        assertUnseen(split.shadows.look("hidden", split.shadowStyle))
        assertEquals(dark, split.shadows.look("here", split.shadowStyle).shadow)
        assertEquals(text.look("hidden", style).background, split.text.look("hidden", style).background)
    }

    /** Android 11 and older draw a solid one as see-through as its letters. */
    @Test fun aSolidGlowIsAHairLessThanSolid() {
        val split = splitGradients(render("""<span class="glow">glow <span class="candy">candy</span></span>"""), style)!!
        val glow = split.shadows.look("candy", split.shadowStyle).shadow!!.color
        assertTrue(glow.alpha < 1f)
        assertEquals(254f / 255f, glow.alpha, 0.001f)
        assertEquals(Color.Magenta, glow.copy(alpha = 1f))
    }
}
