package com.cytube.mobile.ui.channel

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.ChatMessage
import com.cytube.mobile.net.Emote
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.HiddenMessages
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a channel's CSS hides, and emotes drawn no bigger than their
 *  picture, as the website does. Shapes taken from sneedtv's CSS. */
class ChannelCssHidesTest {

    private val css = """
        [title="/reverse"] {display: none;}
        [title="/reverse"] + .channel-emote {transform:scaleX(-1);}
        [title="/shaking"] + .channel-emote { animation: shaking 0.2s infinite step-end; }
        @keyframes shaking { 0% { transform: translate(0px, 0px) } 20% { transform: translate(-2px, 0px) } }
        div[class^='chat-msg-spambot'] {display:none}
        .chat-msg-Troll { display: none }
        .chat-msg-Joker .username { display: none; }
        div[class^="chat-msg-other"] img{blur(5px);}
        img[src="https://files.example/off.gif"]{display:none!important}
        .channel-emote[src='http://files.example/off2.gif'] { display: none }
        .channel-emote { max-height: 90px; max-width: 90px; }
    """

    private val style = ChannelStyle.parse(css, "https://cytu.be/r/example")

    @Test fun picturesItHidesByAddress() {
        // As chat asks for them: the http one over https.
        assertEquals(
            setOf("https://files.example/off.gif", "https://files.example/off2.gif"),
            style.effects.hiddenImages
        )
    }

    @Test fun whoseMessagesItHides() {
        val hidden = style.hiddenMessages
        assertEquals(setOf("spambot"), hidden.prefixes)
        assertEquals(setOf("Troll"), hidden.names)
        assertTrue(hidden.hides("spambot123"))
        assertTrue(hidden.hides("Troll"))
        // A name only partly hidden (its username, not the message), another
        // rule's pictures, and capitals that don't match: not hidden.
        assertFalse(hidden.hides("Joker"))
        assertFalse(hidden.hides("other1"))
        assertFalse(hidden.hides("troll"))
        assertFalse(hidden.hides("Spambot1"))
    }

    @Test fun chatLeavesOutAPictureItHides() {
        val emotes = EmoteSet.from(
            listOf(
                Emote(name = "/off", image = "https://files.example/off.gif", source = ""),
                Emote(name = "/pepe", image = "https://files.example/pepe.png", source = "")
            )
        )!!.withEffects(style.effects)
        val r = ChatHtml.render(raw = "look /off here /pepe", greentext = false, linkColor = Color.Unspecified, showImages = true, emotes = emotes)
        assertEquals(listOf("https://files.example/pepe.png"), r.imageUrls)
        assertTrue("no double space where it was", r.text.text.startsWith("look here "))
    }

    @Test fun aVisibleModifierStaysAsTheWebsiteShowsIt() {
        // "/shaking" has no rule hiding it: like the website, it's drawn, then
        // the shaking emote. Its picture is a see-through 1x1 one, which
        // emoteBoxHeight draws its own size rather than as a blank square.
        val modifier = style.effects.modifiers.getValue("/shaking")
        assertFalse(modifier.hidden)
        assertTrue(modifier.target.animation != null)
    }

    private fun message(from: String) = ChatMessage(username = from, html = "hi", timestamp = 1L, addClass = null, shadow = false)

    @Test fun messagesFromThoseItHidesAreLeftOut() {
        val state = ChannelUiState(
            localUser = "spambotfan",
            messages = listOf(message("spambot7"), message("alice"), message("Troll"), message("spambotfan")).toPersistentList()
        )
        val after = state.withHiddenMessages(style.hiddenMessages)
        assertEquals("never our own", listOf("alice", "spambotfan"), after.messages.map { it.username })
        assertTrue(after.hidesMessagesFrom("spambot8"))
        assertFalse(after.hidesMessagesFrom("alice"))
    }

    // ---- emotes no bigger than their own picture ----

    private val phone = Density(density = 2.75f, fontScale = 1f)

    @Test fun anEmoteIsDrawnNoBiggerThanItsPicture() {
        assertEquals(28f, emoteBoxHeight(28f, null, phone), 0.001f)
        // A 1x1 marker: one dp, as one CSS pixel on the website.
        assertEquals(1f, emoteBoxHeight(28f, 1, phone), 0.001f)
        assertEquals(22f, emoteBoxHeight(28f, 22, phone), 0.001f)
        // Bigger than chat draws emotes: chat's size, as now.
        assertEquals(28f, emoteBoxHeight(28f, 40, phone), 0.001f)
        // Its size stays in dp whatever the text size (Android scales big
        // text less than small, so that's not simply 22 / 1.3 sp).
        val bigText = Density(2.75f, 1.3f)
        assertEquals(22f, with(bigText) { emoteBoxHeight(28f, 22, bigText).sp.toDp().value }, 0.05f)
    }

    private class Picture(private val w: Int, private val h: Int) : Drawable() {
        override fun getIntrinsicWidth() = w
        override fun getIntrinsicHeight() = h
        override fun draw(canvas: Canvas) = Unit
        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit
        @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSPARENT
    }

    private fun painterFor(picture: Drawable): SharedEmotePainter {
        val share = EmoteShare(
            load = { _, done -> done(picture); {} },
            stillOf = { null },
            makeStill = { _, _ -> null },
            scheduler = { _, _ -> {} }
        )
        return SharedEmotePainter(share, EmoteShare.Key("https://cdn.example/e.webp", 77), held = false).also { it.onRemembered() }
    }

    @Test fun thePainterNoticesAPictureSmallerThanAskedFor() {
        val marker = painterFor(Picture(1, 1))
        assertEquals(1, marker.naturalHeightPx)
        assertEquals(1f, marker.shape!!, 0.001f)
        // Asked for 77 px and decoded at that (or more): its own size isn't known.
        assertNull(painterFor(Picture(154, 77)).naturalHeightPx)
    }

    @Test fun itsOwnHeightIsRemembered() {
        EmoteAspect.record("https://cdn.example/marker.webp", 1f, 1)
        EmoteAspect.record("https://cdn.example/marker.webp", 1f)
        assertEquals(1, EmoteAspect.naturalHeightPx("https://cdn.example/marker.webp"))
        assertNull(EmoteAspect.naturalHeightPx("https://cdn.example/never-seen.webp"))
    }
}
