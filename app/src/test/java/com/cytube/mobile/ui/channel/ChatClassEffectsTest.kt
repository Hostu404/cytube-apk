package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.Emote
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.TextShadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a channel's classes do to the emotes and text in them: excerpts
 *  from a real channel's imported stylesheet. */
class ChatClassEffectsTest {

    private val css = """
        .brody img { animation: imgSway linear 1.20s; animation-iteration-count: infinite; transform-origin: 50% 50%; }
        .dogflip img.image-embed-small, .dogflip img.channel-emote { animation: marioDog linear 400ms; animation-iteration-count: infinite; transform-origin: 50% 50%; }
        .humanbean img { animation: realHero linear 1000ms; animation-iteration-count: infinite; }
        .spoiler img { filter: blur(8px) }
        .chat-msg-Bob img { transform: scaleX(-1) }
        .flashy { color: hsla(0,0%,0%,.9); text-align: center; animation: move linear 2000ms infinite; }
        .dankestMeme { font-weight: bold!important; animation-name: dankMods; animation-duration: 0.3s; animation-direction:alternate; animation-iteration-count:infinite; }
        @keyframes imgSway { 0% { transform: translate(0px, 0px) rotate(0deg); } 25% { transform: translate(-5px, 5px) rotate(15deg); } 100% { transform: translate(0px, 0px) rotate(0deg); } }
        @keyframes marioDog { 0% { transform: scaleX(-1); } 49% { transform: scaleX(-1); } 50% { transform: scaleX(1); } 100% { transform: scaleX(1); } }
        @keyframes realHero { 0% { transform: scaleX(-1); } 50% { transform: scaleX(1); } 100% { transform: scaleX(1); } }
        @keyframes move { 0% { text-shadow: 4px -4px 0 hsla(0,100%,50%,1), 3px -3px 0 hsla(0,100%,50%,1) } 50% { text-shadow: -4px 4px 0 hsla(180,100%,50%,1), -3px 3px 0 hsla(180,100%,50%,1) } 100% { text-shadow: 4px -4px 0 hsla(0,100%,50%,1) } }
        @keyframes dankMods { 0% { color:#009; } 25% { color:#090; } 50% { color:#F60; } 75% { color:#906; } }
    """

    private val style = ChannelStyle.parse(css)

    private fun render(raw: String): ChatHtml.Rendered {
        val emotes = EmoteSet.from(listOf(Emote(name = "/pepe", image = "https://files.example/pepe.png", source = "")))
            .withEffects(style.effects)
        return ChatHtml.render(raw = raw, greentext = false, linkColor = Color.Unspecified, showImages = true, emotes = emotes)
    }

    @Test fun classesThatAnimateTheEmotesInThem() {
        val fx = style.effects.classFx
        assertEquals(setOf("brody", "dogflip", "humanbean"), fx.keys)
        assertTrue(fx.values.all { it.target.animation?.isInfinite == true })
        // Not the app's own spoilers, or one person's messages.
        assertTrue("spoiler" !in fx && fx.keys.none { it.startsWith("chat-msg-") })
    }

    @Test fun anEmoteInsideOneIsDrawnWithIt() {
        // As a filter writes it: the emote's code on its own, between spaces,
        // which is the only way it becomes an emote on the website too.
        val r = render("""<span class="dogflip">look /pepe </span> /pepe""")
        assertEquals(2, r.imageUrls.size)
        val inside = r.fx[r.imageUrls[0]]
        assertNotNull(inside)
        assertEquals(".dogflip", inside!!.modifier.name)
        assertEquals(listOf("https://files.example/pepe.png"), inside.urls)
        // The one outside it is plain.
        assertEquals("https://files.example/pepe.png", r.imageUrls[1])
        assertNull(r.fx[r.imageUrls[1]])
    }

    @Test fun aGlowThatMoves() {
        val flashy = style.effects.textLooks.getValue("flashy")
        assertNotNull(flashy.animation)
        assertTrue(flashy.animatesColor)
        // Its first shadow, keyframe by keyframe: red up-right, then cyan
        // down-left half way through, as the page shows it.
        val start = flashy.shadowAt(0L)!!
        assertEquals(TextShadow(0xFFFF0000.toInt(), 4f, -4f, 0f), start)
        val half = flashy.shadowAt(1_000L)!!
        assertEquals(-4f, half.x, 0.01f)
        assertEquals(4f, half.y, 0.01f)
        assertEquals(0xFF00FFFF.toInt(), half.color)
        // Its colour doesn't change, only its glow.
        assertNull(flashy.colorAt(500L))
    }

    @Test fun aColourThatChanges() {
        val dank = style.effects.textLooks.getValue("dankestMeme")
        assertEquals(true, dank.bold)
        assertEquals(0xFF000099.toInt(), dank.colorAt(0L))
        assertNull(dank.shadowAt(0L))
    }
}
