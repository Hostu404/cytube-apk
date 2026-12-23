package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.ChatMessage
import com.cytube.mobile.net.Emote
import com.cytube.mobile.net.EmoteEffects
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.TextLook
import com.cytube.mobile.net.colorsOnly
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Messages sent with a chat command (/me, /sp, /shout, /d, /a), as CyTube's
 *  server sends them, shown as the website shows them. */
class ChatCommandsTest {

    private fun message(from: String, html: String, meta: String = "{}", time: Long = 1000L, isPm: Boolean = false) = ChatMessage.from(
        JSONObject().put("username", from).put("msg", html).put("time", time).put("meta", JSONObject(meta)), isPm
    )
    private val waves = message("Dan", "waves", """{"addClass":"action","action":true}""")
    private val shouts = """{"addClass":"shout","addClassToNameAndTimestamp":true,"forceShowName":true}"""
    private val admin = """{"superadminflair":{"labelclass":"label-info","icon":"glyphicon-globe"},"forceShowName":true}"""

    private fun effects(css: String = "", tv: Boolean = false): EmoteEffects {
        val effects = ChannelStyle.parse(css).effects
        return if (tv) effects.withTextLooks(effects.textLooks.colorsOnly(), styled = true, colorsOnly = true)
        else effects.withTextLooks(effects.textLooks, styled = true)
    }

    private val smile = EmoteSet.from(listOf(Emote(":smile:", "https://example.com/smile.png", "")))
    private fun spoiler(html: String, reveal: Boolean = false, revealed: Set<Int> = emptySet(), links: Color = Color.Blue) = ChatHtml.render(
        raw = html, greentext = false, linkColor = links, showImages = true, emotes = smile,
        revealSpoilers = reveal, revealedSpoilers = revealed, spoiler = true
    )

    @Test fun whatTheServerSaysOfThem() {
        assertTrue(waves.action)
        assertFalse(waves.alwaysNamed)
        val shout = message("Mod", "film at nine", shouts)
        assertTrue(shout.alwaysNamed && shout.nameAsKind && !shout.action)
        val drink = message("Mod", "sip drink!", """{"addClass":"drink","forceShowName":true}""")
        assertTrue(drink.alwaysNamed && !drink.nameAsKind)
        assertEquals("label-info", message("Boss", "hello", admin).adminLabel)
        val plain = message("Dan", "hi")
        assertFalse(plain.action || plain.alwaysNamed || plain.nameAsKind)
        assertNull(plain.adminLabel)
        // A PM is never one, and always looks like a PM.
        assertFalse(message("Dan", "waves", """{"addClass":"action","action":true}""", isPm = true).action)
    }

    @Test fun someHaveTheirNameStraightAfterAnotherToo() {
        val before = message("mod", "hi", time = 1000L)
        fun goesUnder(html: String, meta: String = "{}") = continuesGroup(before, message("Mod", html, meta, time = 2000L))
        assertTrue(goesUnder("again"))
        assertTrue(goesUnder("secret", """{"addClass":"spoiler"}"""))
        assertFalse(goesUnder("film at nine", shouts))
        assertFalse(goesUnder("sip drink!", """{"addClass":"drink","forceShowName":true}"""))
        assertFalse(goesUnder("hello", admin))
        // Nobody passes for somebody else with a name in bold.
        assertFalse(goesUnder(" <strong>Ann: </strong> I love you all"))
        assertTrue(goesUnder("so <strong>Ann: </strong> she said"))
    }

    @Test fun aMeAndAShoutLookAsOnTheWebsite() {
        val chat = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
        val action = ChatHtml.styleOf(ChatHtml.kindLookOf(effects(), "action")!!, chat)
        assertEquals(Color(0xFF888888), action.color)
        assertEquals(FontStyle.Italic, action.fontStyle)
        assertEquals(14f, action.fontSize.value, 0.001f)
        val shout = ChatHtml.styleOf(ChatHtml.kindLookOf(effects(), "shout")!!, chat)
        assertEquals(Color.Red, shout.color)
        assertEquals(FontWeight.Bold, shout.fontWeight)
        assertEquals(24f, shout.fontSize.value, 0.001f)
        // Lighter where the rest of chat is.
        val overVideo = ChatHtml.kindLookOf(effects(), "action", overVideo = true)!!
        assertEquals(true, overVideo.italic)
        assertTrue(ChatHtml.colorOf(overVideo)!!.red > action.color.red)
        for (kind in listOf("spoiler", "drink", "poll-notify", "greentext", null)) assertNull(ChatHtml.kindLookOf(effects(), kind))
    }

    @Test fun theChannelsOwnLookGoesOverIt() {
        val css = ".shout { color: #60a0ff; font-size: 150% } .action { color: lime; font-style: normal }"
        assertEquals(
            TextLook(color = 0xFF60A0FF.toInt(), bold = true, scale = 1.5f),
            ChatHtml.kindLookOf(effects(css), "shout")
        )
        assertEquals(TextLook(color = 0xFF00FF00.toInt(), italic = false), ChatHtml.kindLookOf(effects(css), "action"))
        // TV has a channel's colours alone, over the website's own look.
        assertEquals(
            TextLook(color = 0xFF60A0FF.toInt(), bold = true, scale = 24f / 14f),
            ChatHtml.kindLookOf(effects(css, tv = true), "shout")
        )
    }

    @Test fun aMeStartsWithItsSendersName() {
        val name = actionName(waves, effects())
        assertEquals("Dan ", name.text)
        val tag = name.getStringAnnotations(CHAT_NAME_TAG, 0, name.length).single()
        assertEquals("Dan", tag.item)
        assertEquals(0 to 3, tag.start to tag.end)
        // Green all through, as "/me >grins" is there.
        val green = actionName(message("Dan", "&gt;grins", """{"addClass":"greentext","action":true}"""), effects())
        assertEquals(Color(0xFF789922), green.spanStyles.single().item.color)
    }

    @Test fun howTheirNamesAreDrawn() {
        val red = ChatHtml.kindLookOf(effects(), "shout")
        val shout = message("Mod", "film at nine", shouts)
        val withHat = shout.copy(modFlair = 2.0)
        assertEquals(Color.Green, nameStyleOf(message("Dan", "hi"), Color.Green, null).color)
        // As the shout is, but for a moderator's rank.
        assertEquals(Color.Unspecified, nameStyleOf(shout, Color.Green, red).color)
        assertEquals(Color.Green, nameStyleOf(withHat, Color.Green, red).color)
        // That shows on a gradient too, which takes a brush.
        val candy = ChatHtml.kindLookOf(effects(".shout { background: linear-gradient(to right, red, lime); -webkit-background-clip: text }"), "shout")
        assertNotNull(candy!!.gradient)
        assertNotNull(nameStyleOf(withHat, Color.Green, candy).brush)
        assertNull(nameStyleOf(shout, Color.Green, candy).brush)
        // On a label, with the colon in it.
        val label = nameStyleOf(message("Boss", "hello", admin), Color.Green, null)
        assertEquals(Color.White to Color(0xFF5BC0DE), label.color to label.background)
        assertTrue(nameStyleOf(message("Boss", "hello", admin.replace("label-info", "label-odd")), Color.Green, null).background.alpha == 1f)
        val prefix = chatNamePrefix("Boss", isPm = false, color = label.color, style = label)
        assertEquals("\u00A0Boss:  ", prefix.text)
        val on = prefix.spanStyles.single { it.item.background == label.background }
        assertEquals(0 to prefix.length - 1, on.start to on.end)
    }

    @Test fun aGradientsLettersAreNotLostOnAHighlight() {
        val styled = EmoteSet.EMPTY.withEffects(effects(".marker { background: yellow } .candy { background: linear-gradient(to right, red, lime); -webkit-background-clip: text }"))
        val text = ChatHtml.render("""<span class="marker">a <span class="candy">word</span></span>""", false, Color.Unspecified, true, styled).text
        assertEquals(Color.Transparent, text.spanStyles.single { it.item.brush != null }.item.background)
    }

    @Test fun allOfAMessageHidden() {
        val html = """the <strong>butler</strong> :smile: <a href="https://example.com">did</a> it"""
        val hidden = spoiler(html)
        assertEquals("the butler :smile: did it", hidden.text.text)
        val block = hidden.text.spanStyles.single { it.item == ChatHtml.HIDDEN_SPOILER }
        assertEquals(0 to hidden.text.length, block.start to block.end)
        // Nothing in it is there to see, or to tap, until it's shown.
        assertTrue(hidden.imageUrls.isEmpty())
        assertNull(ChatHtml.linkAt(hidden.text, hidden.text.text.indexOf("did") + 1))
        assertEquals(listOf(0), ChatHtml.spoilersAt(hidden.text, 1))

        val shown = spoiler(html, revealed = setOf(0))
        assertTrue(shown.text.spanStyles.none { it.item == ChatHtml.HIDDEN_SPOILER })
        assertEquals(listOf("https://example.com/smile.png"), shown.imageUrls)
        assertNotNull(ChatHtml.linkAt(shown.text, shown.text.text.indexOf("did") + 1))
        // A tap hides it again.
        assertEquals(listOf(0), ChatHtml.spoilersAt(shown.text, 1))
        // Plain words too; and TV shows it all, as it does any spoiler.
        assertTrue(spoiler("no markup at all").text.spanStyles.any { it.item == ChatHtml.HIDDEN_SPOILER })
        assertTrue(spoiler("no markup at all", reveal = true).text.spanStyles.none { it.item == ChatHtml.HIDDEN_SPOILER })
    }

    @Test fun oneHiddenWithinIt() {
        val html = """outer <span class="spoiler">inner</span>"""
        assertEquals(listOf(0, 1), ChatHtml.spoilersAt(spoiler(html).text, 8))
        // Shown, it still hides what's within: that's another tap.
        val text = spoiler(html, revealed = setOf(0)).text
        val block = text.spanStyles.single { it.item == ChatHtml.HIDDEN_SPOILER }
        assertEquals("inner", text.text.substring(block.start, block.end))
    }
}
