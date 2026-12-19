package com.cytube.mobile.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plain settings read out of channels' scripts (never run), as big
 *  channels write them, and emote modifiers from their linked stylesheets. */
class ChannelScriptTest {

    @Test fun theEmoteLimitAScriptSets() {
        val v4c = "window.CHANNEL.bot = \"v4cbot\";\nwindow.EMOTESPERLINE = 8;\n" +
            "// ^^ change this for the maximum emotes per line. 0 effectively disables emotes, -1 or below should disable limiting\n"
        assertEquals(8, ChannelScript.emotesPerMessage(v4c))
        assertEquals(3, ChannelScript.emotesPerMessage("//Maximum amount of emotes allowed per message\nwindow.EMOTESPERLINE = 3;"))
        assertEquals(0, ChannelScript.emotesPerMessage("window.EMOTESPERLINE = 0;"))
        assertNull(ChannelScript.emotesPerMessage("window.EMOTESPERLINE = -1;"))
        assertNull(ChannelScript.emotesPerMessage("// window.EMOTESPERLINE = 2;"))
        assertNull(ChannelScript.emotesPerMessage("/*\nwindow.EMOTESPERLINE = 2;\n*/"))
        assertNull(ChannelScript.emotesPerMessage("if (x) { foo(window.EMOTESPERLINE = 2) }"))
        assertNull(ChannelScript.emotesPerMessage(""))
        // The last one set counts.
        assertEquals(5, ChannelScript.emotesPerMessage("window.EMOTESPERLINE = 8;\nEMOTESPERLINE = 5"))
    }

    @Test fun emoteModifiersFromALinkedStylesheet() {
        val linked = ChannelStyle.parse(
            "[title=\"/spin\"] {display: none} [title=\"/spin\"] + .channel-emote {transform: rotate(90deg)}" +
                "[title=\"/flip\"] {display: none} [title=\"/flip\"] + .channel-emote {transform: scaleX(-1)}"
        )
        val own = ChannelStyle.parse("[title=\"/flip\"] {display: none} [title=\"/flip\"] + .channel-emote {transform: scaleY(-1)}")
        val page = ChannelStyle.parsePage(
            listOf(
                ("[title=\"/spin\"] {display: none} [title=\"/spin\"] + .channel-emote {transform: rotate(90deg)}" +
                    "[title=\"/flip\"] {display: none} [title=\"/flip\"] + .channel-emote {transform: scaleX(-1)}") to "https://example.com/fx.css",
                "[title=\"/flip\"] {display: none} [title=\"/flip\"] + .channel-emote {transform: scaleY(-1)}" to "https://cytu.be/r/x"
            ),
            "https://cytu.be/r/x"
        )
        val mods = page.effects.modifiers
        assertEquals(setOf("/spin", "/flip"), mods.keys)
        // The channel's own, which comes last, wins.
        assertEquals(own.effects.modifiers["/flip"]?.target, mods["/flip"]?.target)
        assertTrue(linked.effects.modifiers.keys.containsAll(mods.keys))
    }
}
