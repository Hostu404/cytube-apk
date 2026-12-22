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

    @Test(timeout = 5_000)
    fun aPictureMadeToBeSlowStillReadsFast() {
        val css = (1..150).joinToString("\n") {
            """.chat-msg-Bob$it .username::after {content: ""; width: 20px; height: 10px; background: url(${" ".repeat(980)}x}"""
        }
        assertNull(flair(css, "Bob1"))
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

    @Test fun aNameInItsOwnColours() {
        val gold = flair(""".chat-msg-Bob .username {color: #ffd700}""", "Bob")!!
        assertEquals(0xFFFFD700.toInt(), gold.look!!.color)
        assertTrue(gold.before.isEmpty() && gold.after.isEmpty() && gold.replacement == null)
        // A gradient cut out of it, a glow, or a colour that changes.
        val gradient = flair(
            """.chat-msg-Bob strong.username {background: linear-gradient(to right, red, blue); -webkit-background-clip: text; color: transparent}""",
            "Bob"
        )!!.look!!
        assertEquals(listOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt()), gradient.gradient)
        assertEquals(
            TextShadow(0xFF00FFFF.toInt(), 0f, 0f, 6f),
            flair("""#messagebuffer .chat-msg-Bob span:nth-child(2) {text-shadow: 0 0 6px #0ff}""", "Bob")!!.look!!.shadow
        )
        val rainbow = flair(
            """.chat-msg-Bob .username {animation: hue 2s infinite linear} @keyframes hue {0% {color: red} 100% {color: blue}}""",
            "Bob"
        )!!.look!!
        assertTrue(rainbow.animatesColor)
        assertEquals(0xFFFF0000.toInt(), rainbow.colorAt(0L))
        // With a cake as well, and for everyone whose name starts so.
        val both = flair(""".chat-msg-Bob .username {color: red} .chat-msg-Bob .username::after {content: "🎂"}""", "Bob")!!
        assertEquals(0xFFFF0000.toInt(), both.look!!.color)
        assertEquals(listOf(FlairPart.Text("🎂")), both.after)
        assertEquals(0xFF00FF00.toInt(), flair("""div[class^='chat-msg-Bot'] .username {color: #0f0}""", "Bot7")!!.look!!.color)
        // Other people's names, and everyone's, aren't this.
        assertNull(flair(""".chat-msg-Bob .username {color: red}""", "Ann"))
        assertNull(flair(""".username {color: red}""", "Bob"))
    }
}
