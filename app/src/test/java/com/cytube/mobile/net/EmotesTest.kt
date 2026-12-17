package com.cytube.mobile.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmotesTest {

    @Test
    fun `replaces single-token emote with img tag`() {
        val emote = Emote(name = ":smile:", image = "https://example.com/smile.png", source = "")
        val emoteSet = EmoteSet.from(listOf(emote))

        val result = emoteSet.apply("Hello :smile: world")
        assertEquals(
            """Hello <img class="channel-emote" title=":smile:" src="https://example.com/smile.png"> world""",
            result
        )
    }

    @Test
    fun `does not corrupt dollar signs or backslashes in non-matching tokens`() {
        val emote = Emote(name = ":smile:", image = "https://example.com/smile.png", source = "")
        val emoteSet = EmoteSet.from(listOf(emote))

        val message = "It costs $100 or $50 with \\path\\to\\file"
        val result = emoteSet.apply(message)
        assertEquals(message, result)
    }

    @Test
    fun `correctly handles multi-word spaced emotes`() {
        val emote = Emote(name = "kappa pride", image = "https://example.com/kappapride.png", source = "")
        val emoteSet = EmoteSet.from(listOf(emote))

        val result = emoteSet.apply("Look at kappa pride here")
        assertTrue(result.contains("""<img class="channel-emote" title="kappa pride""""))
    }

    // A pattern that can never match but tries every way of splitting the
    // text first. Sent as an emote's source it's never run: the pattern is
    // made from the emote's name (EmoteSet.spacedPattern), so this returns at
    // once, on a phone as much as here. (A time limit that relied on the
    // regex reading its text a character at a time only ever worked here:
    // Android's regex copies the text and matches it in native code.)
    private val runaway = Emote(name = "slow one", image = "https://example.com/slow.png", source = "(.*a){12}x")
    private val runawayInput = "a".repeat(40)
    private val slowTag = """<img class="channel-emote" title="slow one" src="https://example.com/slow.png">"""

    @Test(timeout = 5_000)
    fun `a pattern the server sends is never run, the name decides`() {
        val smile = Emote(name = ":smile:", image = "https://example.com/smile.png", source = "")
        val emoteSet = EmoteSet.from(listOf(runaway, smile))

        val result = emoteSet.apply("$runawayInput :smile:")
        assertEquals(
            """$runawayInput <img class="channel-emote" title=":smile:" src="https://example.com/smile.png">""",
            result
        )
        assertFalse(emoteSet.mightMatch(runawayInput))
        // The emote itself still works, by its name.
        assertTrue(emoteSet.mightMatch("$runawayInput slow one"))
        assertEquals("$runawayInput $slowTag", emoteSet.apply("$runawayInput slow one"))
    }

    @Test
    fun `a spaced emote's pattern is its name as plain text, a whole phrase, in any case`() {
        val pattern = EmoteSet.spacedPattern("a.b (c)+ d")
        assertTrue(pattern.containsMatchIn("x a.b (c)+ d y"))
        assertTrue(pattern.containsMatchIn("A.B (C)+ D"))
        assertFalse("regex characters are only themselves", pattern.containsMatchIn("x aXb (c)+ d"))
        assertFalse("not the end of a longer word", pattern.containsMatchIn("xa.b (c)+ d"))
        assertFalse("not the start of a longer word", pattern.containsMatchIn("a.b (c)+ dx"))
    }

    @Test
    fun `a spaced emote's name is matched as chat has it, escaped`() {
        val heart = Emote(name = "<3 you", image = "https://example.com/h.png", source = "")
        val set = EmoteSet.from(listOf(heart))
        // The server sends chat HTML-escaped, so that's what the name matches.
        assertTrue(set.apply("love &lt;3 you").contains("""title="&lt;3 you""""))
        assertFalse(set.mightMatch("love <3 you"))
    }

    // CyTube's "import emotes" takes a channel's list as given, so the same
    // emote can be in it twice; the emote sheet keys its tiles on them.
    @Test
    fun `an emote listed twice is kept once, the later one winning`() {
        val first = Emote(name = ":pog:", image = "https://example.com/a.png", source = "")
        val again = Emote(name = ":pog:", image = "https://example.com/b.png", source = "")
        val smile = Emote(name = ":smile:", image = "https://example.com/smile.png", source = "")
        val set = EmoteSet.from(listOf(first, smile, again, smile))

        assertEquals(listOf(":pog:", ":smile:"), set.all.map { it.name })
        assertEquals("https://example.com/b.png", set.all.first().image)
        assertTrue(set.apply(":pog:").contains("https://example.com/b.png"))
    }

    @Test
    fun `emotes with nothing to show are left out`() {
        val set = EmoteSet.from(
            listOf(
                Emote(name = ":gone:", image = "", source = ""),
                Emote(name = "", image = "https://example.com/x.png", source = ""),
                Emote(name = ":ok:", image = "https://example.com/ok.png", source = "")
            )
        )
        assertEquals(listOf(":ok:"), set.all.map { it.name })
    }

    @Test
    fun `an update whose image was refused adds no empty emote`() {
        val set = EmoteSet.from(listOf(Emote(name = ":ok:", image = "https://example.com/ok.png", source = "")))
            .withUpdated(Emote(name = ":bad:", image = "", source = ""))
        assertEquals(listOf(":ok:"), set.all.map { it.name })
    }
}
