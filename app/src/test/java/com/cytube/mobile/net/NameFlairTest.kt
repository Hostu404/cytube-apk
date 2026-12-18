package com.cytube.mobile.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What channels' CSS adds to people's names in chat, read as the website
 *  shows it (the first case is from a real channel's CSS). */
class NameFlairTest {

    private fun flair(css: String, name: String) = ChannelStyle.parse(css).nameFlairs.forName(name)

    @Test fun aNameShownAsAnother() {
        val css = """
            .chat-msg-Fukmi span:nth-child(2)::before { content: "Fukmas: "; font-weight: bold; }
            .chat-msg-Fukmi .username { display: none; }
        """
        val f = flair(css, "Fukmi")!!
        assertEquals("Fukmas", f.replacement)
        assertTrue(f.before.isEmpty() && f.after.isEmpty())
        assertNull(flair(css, "Someone"))
        // Hidden, with nothing in its place: the name stays.
        assertNull(flair(".chat-msg-Bob .username {display: none}", "Bob"))
    }

    @Test fun aCakeOnSomeonesBirthday() {
        assertEquals(listOf(FlairPart.Text("🎂")), flair(""".chat-msg-Bob .username::after {content: "🎂"}""", "Bob")!!.after)
        // As CSS escapes it, and the old one-colon way.
        assertEquals(listOf(FlairPart.Text("🎂")), flair(""".chat-msg-Bob .username:before {content: "\1F382 "}""", "Bob")!!.before)
        assertEquals(
            listOf(FlairPart.Text("★", 0xFFFFD700.toInt())),
            flair("""#messagebuffer .chat-msg-Bob strong.username::after {content: '\2605'; color: #ffd700}""", "Bob")!!.after
        )
        // At the start of their line, which is next to the name.
        assertEquals(listOf(FlairPart.Text("👑")), flair(""".chat-msg-Bob::before {content: "👑"}""", "Bob")!!.before)
        // After the whole message isn't.
        assertNull(flair(""".chat-msg-Bob::after {content: "x"}""", "Bob"))
    }

    @Test fun pictures() {
        assertEquals(
            listOf(FlairPart.Picture("https://example.com/cake.gif")),
            flair(""".chat-msg-Bob .username::before {content: url("http://example.com/cake.gif")}""", "Bob")!!.before
        )
        assertEquals(
            listOf(FlairPart.Picture("https://example.com/b.png", 2f)),
            flair(
                """.chat-msg-Bob .username::after {content: ""; display: inline-block; width: 20px; height: 10px;
                   background: url('https://example.com/b.png') no-repeat center / contain}""",
                "Bob"
            )!!.after
        )
    }

    @Test fun nothingBadGetsIn() {
        for (url in listOf("javascript:alert(1)", "data:image/svg+xml;base64,PHN2Zz4=", "file:///sdcard/x.png", "ftp://x/y.png")) {
            assertNull(url, flair(""".chat-msg-Bob .username::before {content: url("$url")}""", "Bob"))
        }
        // No control or text-reversing characters, and only a few of them.
        val text = (flair(""".chat-msg-Bob .username::after {content: "\202E abc\0007${"x".repeat(100)}"}""", "Bob")!!.after.single() as FlairPart.Text).text
        assertTrue(text, text.none { it == '\u202E' || it == '\u0007' } && text.startsWith("abc") && text.length <= 32)
        // Nothing for a rule that doesn't say what to show.
        assertNull(flair(""".chat-msg-Bob .username::after {color: red}""", "Bob"))
    }

    @Test fun laterRulesAndOtherStylesheets() {
        assertNull(flair(""".chat-msg-Bob .username::after {content: "a"} .chat-msg-Bob .username::after {content: none}""", "Bob"))
        val first = ChannelStyle.parse(""".chat-msg-Bob .username::after {content: "a"}""").nameFlairs
        val second = ChannelStyle.parse(""".chat-msg-Bob .username::after {content: "b"} .chat-msg-Ann::before {content: "c"}""").nameFlairs
        val both = first.then(second)
        assertEquals(listOf(FlairPart.Text("b")), both.forName("Bob")!!.after)
        assertEquals(listOf(FlairPart.Text("c")), both.forName("Ann")!!.before)
        // Everyone whose name starts so: the longest start that fits.
        val bots = ChannelStyle.parse(
            """div[class^='chat-msg-Bot']::before {content: "🤖"} div[class^="chat-msg-BotX"]::before {content: "X"}"""
        ).nameFlairs
        assertEquals(listOf(FlairPart.Text("🤖")), bots.forName("Bot123")!!.before)
        assertEquals(listOf(FlairPart.Text("X")), bots.forName("BotX1")!!.before)
        assertNull(bots.forName("Bob"))
        assertEquals(
            listOf(FlairPart.Text("ab")),
            flair(""".chat-msg-Bob .username::after {content: "a" attr(title) counter(x) "b"}""", "Bob")!!.after
        )
    }
}
