package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.ChatMessage
import com.cytube.mobile.net.Emote
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.FlairPart
import com.cytube.mobile.net.TextShadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** More of what big channels' CSS does (their own rules, as written):
 *  people's message colours, the user list's names, animations from
 *  another stylesheet, and a few smaller things. */
class ChannelLooksMoreTest {

    @Test fun peoplesMessageColours() {
        val css = """
            .chat-msg-2kings { color: #028A43; }
            .chat-msg-Hollis { color: #FDD5B4; }
            div.chat-msg-mibblebot > span:nth-child(3) { color: #AAAAFF  ; font-size: 0.6em; line-height: 0.2em }
        """
        val flairs = ChannelStyle.parse(css).nameFlairs
        assertEquals(0xFF028A43.toInt(), flairs.forName("2kings")!!.messageLook!!.color)
        assertEquals(0xFFFDD5B4.toInt(), flairs.forName("Hollis")!!.messageLook!!.color)
        val bot = flairs.forName("mibblebot")!!.messageLook!!
        assertEquals(0xFFAAAAFF.toInt(), bot.color)
        assertEquals(0.6f, bot.scale!!, 0.001f)
        assertNull(flairs.forName("someone"))
    }

    @Test fun theUserListsNames() {
        val css = """
            .userlist-Nisaba         { color: rgb(255,  20, 147) !important; }
            .userlist-Nisaba:after         { content: " (Ксеэкай-кун)"; font-size: 0.9em; }
            [class*=userlist-]:after { font-size: 0.8em; }
            .chat-msg-Bogdabot .username, .userlist-Bogdabot {color:#6dff8d!important;text-shadow:3px 3px 2px #804fd7!important;}
            .chat-msg-BONE_ .username, .userlist-BONE_.userlist_owner{ color:#ffe940 !important;font-weight:bold !important }
            .halloween .userlist-v4cbot { color: #ff8681!important; }
        """
        val style = ChannelStyle.parse(css)
        val list = style.userListFlairs
        val nisaba = list.forName("Nisaba")!!
        assertEquals(0xFFFF1493.toInt(), nisaba.look!!.color)
        assertEquals(listOf(FlairPart.Text("(Ксеэкай-кун)")), nisaba.after)
        val bot = list.forName("Bogdabot")!!.look!!
        assertEquals(0xFF6DFF8D.toInt(), bot.color)
        assertEquals(TextShadow(0xFF804FD7.toInt(), 3f, 3f, 2f), bot.shadow)
        // In chat as well, by the same rule.
        assertEquals(0xFF6DFF8D.toInt(), style.nameFlairs.forName("Bogdabot")!!.look!!.color)
        assertEquals(true, list.forName("BONE_")!!.look!!.bold)
        // Only while the page has a class a script adds: not here.
        assertNull(list.forName("v4cbot"))
    }

    @Test fun animationsFromAnotherStylesheet() {
        val own = ".fast img.channel-emote { animation: marioDog linear 50ms; animation-iteration-count: infinite; }"
        val alone = ChannelStyle.parse(own)
        assertTrue("fast" !in alone.effects.classFx)
        assertTrue("marioDog" in alone.missingAnimations)
        val other = ChannelStyle.parse("@keyframes marioDog { 0% { transform: scaleX(-1); } 50% { transform: scaleX(1); } 100% { transform: scaleX(1); } }")
        val together = ChannelStyle.parse(own, sharedKeyframes = other.keyframes)
        assertNotNull(together.effects.classFx["fast"]?.target?.animation)
        assertTrue(together.missingAnimations.isEmpty())
        // A text colour animation, too.
        val pulse = ChannelStyle.parse(".element { animation: pulse 2400ms infinite; }",
            sharedKeyframes = ChannelStyle.parse("@keyframes pulse { 0% { color: #7F0000; } 50% { color: #FF0000; } 100% { color: #7F0000; } }").keyframes)
        assertEquals(0xFF7F0000.toInt(), pulse.effects.textLooks.getValue("element").colorAt(0L))
    }

    @Test fun aRenameOnTheFirstOfSomeonesMessages() {
        val css = """
            .chat-msg-PotatoBug2 .username { display: none; }
            .chat-msg-PotatoBug2:not(.consecutive) span:nth-child(2):after { content: 'Leave Elolia Alone RIGHT NOW 😭: '; font-weight: 700; }
        """
        assertEquals("Leave Elolia Alone RIGHT NOW 😭", ChannelStyle.parse(css).nameFlairs.forName("PotatoBug2")!!.replacement)
    }

    @Test fun kindsOfMessageItHides() {
        val hidden = ChannelStyle.parse(".server-whisper { font-style: italic; color: #888888; font-size: 8pt; display: none; }").hiddenMessages
        assertTrue(hidden.hidesKind("server-whisper"))
        assertFalse(hidden.hidesKind("shout"))
        assertFalse(hidden.hidesKind(null))
        val state = ChannelUiState().withHiddenMessages(hidden)
        val whisper = ChatMessage(username = "[server]", html = "x joined", timestamp = 0L, addClass = "server-whisper", shadow = false)
        val said = ChatMessage(username = "bob", html = "hi", timestamp = 0L, addClass = null, shadow = false)
        assertTrue(state.hidesMessage(whisper))
        assertFalse(state.hidesMessage(said))
    }

    @Test fun linesTheCssMakes() {
        val css = ".sv-announce-line { display: block; } .chip { display: inline-block; }"
        fun notice(html: String) = ChatHtml.render(
            raw = html, greentext = false, linkColor = Color.Unspecified, showImages = false,
            emotes = EmoteSet.from(emptyList<Emote>()).withEffects(ChannelStyle.parse(css).effects), dropImages = true
        ).text.text
        assertEquals(
            "Leaderboard\nGames\nRules",
            notice("<div><a class=\"sv-announce-line\" href=\"https://example.com\">Leaderboard</a> <span class=\"sv-announce-line\">Games</span> <span class=\"sv-announce-line\">Rules</span></div>")
        )
        assertEquals("one two", notice("<div class=\"chip\">one</div> <div class=\"chip\">two</div>"))
    }
}
