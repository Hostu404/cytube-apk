package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.EmoteSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The channel notice laid out as the page lays it out: headings,
 *  paragraphs, boxes and list items on lines of their own. */
class NoticeLinesTest {

    private fun notice(html: String, css: String = "") = ChatHtml.render(
        raw = html, greentext = false, linkColor = Color.Unspecified, showImages = false,
        emotes = EmoteSet.EMPTY.withEffects(ChannelStyle.parse(css).effects), dropImages = true
    ).text

    @Test fun boxesOnLinesOfTheirOwn() {
        assertEquals("Welcome to the channel\nRules: be nice", notice("<h3>Welcome to the channel</h3>\n<p>Rules: be nice</p>").text)
        assertEquals("Hi\nthere\nyou", notice("Hi <div>there</div> you").text)
        assertEquals("one\ntwo", notice("<div><div>one</div></div><div>two</div>").text)
        // As written within a line, it stays in the line.
        assertEquals("a bold word", notice("a <b>bold</b> <span>word</span>").text)
        // Breaks the notice asks for itself stay as they are.
        assertEquals("one\n\ntwo", notice("one<br><br>two").text)
    }

    @Test fun listsAndHeadings() {
        assertEquals("Rules\n• Be nice\n• No spam", notice("<h2>Rules</h2><ul><li>Be nice</li><li>No spam</li></ul>").text)
        assertEquals("1. First\n2. Second", notice("<ol><li>First</li><li>Second</li></ol>").text)
        val heading = notice("<h1>Big</h1>text")
        assertTrue(heading.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 0 && it.end == 3 })
    }

    @Test fun nothingLeftOfAnEmptyBox() {
        val css = ".snowflake { position: fixed; animation: fall 10s infinite linear } @keyframes fall { 0% { top: -10% } 100% { top: 100% } }"
        val html = "<p>Welcome!</p><div class=\"snowflakes\">" + "<div class=\"snowflake\">❅</div>".repeat(5) + "</div><p>Be nice.</p>"
        assertEquals("Welcome!\nBe nice.", notice(html, css).text)
    }
}
