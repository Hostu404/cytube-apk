package com.cytube.mobile.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** channel-effects.json: extra CSS for channels, kept to looks and motion. */
class ChannelEffectsTest {

    @Test fun onlyLooksAndMotionAreTaken() {
        val css = """
            @import url("https://example.com/more.css");
            .a { display: none; color: red; transform: scale(0); animation: s 1s infinite }
            .b { position: fixed; left: 10px; background: url(https://example.com/x.png); opacity: 0 }
            .c { position: relative; display: inline-block; transform: rotate(5deg) scale(1.5) }
            img.channel-emote { filter: opacity(0); max-height: 1px }
            @media (min-width: 1px) { .d { color: blue } }
            @keyframes s { 50% { opacity: 0; transform: rotate(5deg); left: 10% } }
            .e { color: transparent; text-shadow: 0 0 4px red }
        """
        val kept = ChannelEffects.lookAndMotionOnly(css)
        assertTrue(kept, ".a { color: red; animation: s 1s infinite }" in kept)
        assertTrue(kept, ".b { left: 10px }" in kept)
        assertTrue(kept, ".c { position: relative; display: inline-block; transform: rotate(5deg) scale(1.5) }" in kept)
        assertTrue(kept, "@keyframes s { 50% { transform: rotate(5deg); left: 10% } }" in kept)
        assertTrue(kept, ".e { text-shadow: 0 0 4px red }" in kept)
        for (gone in listOf("none", "scale(0)", "@import", "url(", "opacity", "@media", "fixed", "channel-emote", "transparent")) {
            assertFalse("$gone in $kept", gone in kept)
        }
    }

    @Test fun additionsForEveryChannelAndForOne() {
        val effects = ChannelEffects.parse(
            """{"_how": "x", "effects": [
                {"channel": "all", "why": "a", "added": "2026-12-20", "css": [".x { color: red }"]},
                {"channel": "V4C", "why": "b", "css": [".marq_f,", ".marq_b { position: relative }"]},
                {"channel": "v4c", "why": "c", "css": ".spin-once { display: inline-block }"},
                {"channel": "bad name!", "css": [".y { color: blue }"]},
                {"why": "no channel", "css": [".z { color: blue }"]},
                {"channel": "sneedtv", "why": "nothing it may use", "css": [".w { display: none }"]}
            ]}"""
        )!!
        assertEquals(
            ".x { color: red }\n\n.marq_f,\n.marq_b { position: relative }\n.spin-once { display: inline-block }\n",
            effects.cssFor("v4c")
        )
        assertEquals(".x { color: red }\n", effects.cssFor("sneedtv"))
        assertEquals(setOf("v4c"), effects.channels.keys)
    }

    @Test fun aBrokenFileIsntTaken() {
        assertNull(ChannelEffects.parse("{ not json"))
        assertNull(ChannelEffects.parse("""{"all": ".x { color: red }"}"""))
        assertEquals("", ChannelEffects.Effects().cssFor("v4c"))
    }

    @Test fun itsCssIsReadAsTheChannels() {
        val extra = ChannelEffects.lookAndMotionOnly(".marq_f { position: relative }")
        val style = ChannelStyle.parsePage(
            listOf(".marq_f{animation:m 4s linear infinite} @keyframes m{0%{left:-25%}100%{left:115%}}" to null, extra to null), null
        )
        val motion = style.effects.textLooks["marq_f"]?.motion
        assertEquals("relative", motion?.position)
    }
}
