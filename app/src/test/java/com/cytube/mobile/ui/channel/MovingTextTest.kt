package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.Emote
import com.cytube.mobile.net.EmoteSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text a channel's CSS moves: excerpts from real channels' stylesheets
 *  (v4c's shakes, spins and marquees, spookyvision's pulsing chat blast). */
class MovingTextTest {

    private val css = """
        .literal-shake{animation:shake .09s linear infinite;display:inline-block}
        @keyframes shake{0%,100%{transform:translate3d(0, 2px, 0)}25%{transform:translate3d(4px, 0, 0)}50%{transform:translate3d(0, -2px, 0)}75%{transform:translate3d(-4px, 0, 0)}}
        .spin-once{animation-name:spin-once;animation-duration:2000ms;animation-iteration-count:once;animation-timing-function:linear}
        @keyframes spin-once{from{transform:rotateY(180deg)}to{transform:rotateY(360deg)}}
        .marq_f{-webkit-animation:marquee_f 4.2s linear infinite;animation:marquee_f 4.2s linear infinite}
        @keyframes marquee_f{0%{left:-25%}100%{left:115%}}
        .sv-chat-blast { display: block; animation: sv-blast-heartbeat 1.8s ease-in-out infinite; }
        @keyframes sv-blast-heartbeat { 0%, 100% { transform: scale(1); } 42% { transform: scale(1.02); } }
        .barrel_roll { transition: transform 3s ease; transform: rotate(360deg); }
        .flip { display: inline-block; transform: scaleX(-1) }
        .rainbow { animation: hue 2s infinite } @keyframes hue { to { color: red } }
    """
    private val effects = ChannelStyle.parse(css).effects.let { it.withTextLooks(it.textLooks, styled = true) }

    private fun render(raw: String): ChatHtml.Rendered = ChatHtml.render(
        raw = raw, greentext = false, linkColor = Color.Unspecified, showImages = true,
        emotes = EmoteSet.from(listOf(Emote(name = "/pepe", image = "https://files.example/pepe.png", source = ""))).withEffects(effects)
    )

    @Test fun classesThatMoveTextHaveAMotion() {
        val looks = effects.textLooks
        for (cls in listOf("literal-shake", "spin-once", "marq_f", "sv-chat-blast", "flip")) assertNotNull(cls, looks[cls]?.motion)
        // A full turn that stays put is no motion; a colour change isn't either.
        assertNull(looks["barrel_roll"]?.motion)
        assertNull(looks["rainbow"]?.motion)
    }

    @Test fun aShakeMovesInABoxOfItsOwn() {
        val r = render("""<span class="literal-shake">hello</span> world""")
        assertEquals(1, r.motions.size)
        assertEquals("hello", r.motions.values.single().text.text)
        // Its text stays in its place, to copy or find a mention in.
        assertEquals("hello world", r.movingText!!.text)
        assertEquals("hello world", r.text.text)
    }

    @Test fun whatAlreadyShowedIsDrawnExactlyAsBefore() {
        // The same message, with the channel's CSS moving the text or not:
        // everything but ChatRow's boxes gets the very same text.
        val still = ChannelStyle.parse(".literal-shake{display:inline-block} .red{color:red}").effects
        val moving = ChannelStyle.parse(
            ".literal-shake{animation:shake .09s linear infinite;display:inline-block} @keyframes shake{50%{transform:translate(2px,0)}} .red{color:red}"
        ).effects
        fun with(effects: com.cytube.mobile.net.EmoteEffects) = ChatHtml.render(
            raw = """say <span class="literal-shake">hello <span class="red">there</span></span> <a href="https://example.com">link</a>""",
            greentext = false, linkColor = Color.Blue, showImages = true,
            emotes = EmoteSet.EMPTY.withEffects(effects.withTextLooks(effects.textLooks, styled = true))
        )
        val before = with(still)
        val after = with(moving)
        assertEquals(before.text, after.text)
        assertNull(before.movingText)
        assertEquals(1, after.motions.size)
        // Names and the user list are drawn as they were: a class that only
        // moves gives no name a look.
        val names = ChannelStyle.parse(
            ".chat-msg-Bob .username{display:inline-block;animation:s 1s infinite} @keyframes s{50%{transform:rotate(5deg)}}"
        ).nameFlairs
        assertNull(names.forName("Bob")?.look)
        // A nudge with nothing moving stays part of its line.
        assertNull(ChannelStyle.parse(".up{position:relative;top:-1px;color:red}").effects.textLooks["up"]?.motion)
    }

    @Test fun aTransformDoesntMoveTextThatsPartOfALine() {
        // As on the page: a span is inline unless something makes it a box.
        assertTrue(render("""<span class="spin-once">hi</span>""").motions.isEmpty())
        assertEquals(1, render("""<span class="spin-once" style="display: inline-block">hi</span>""").motions.size)
        assertEquals(1, render("""<div class="sv-chat-blast">Boo!</div>""").motions.size)
    }

    @Test fun offsetsMoveOnlyWhatsPositionedRelative() {
        assertTrue(render("""<span class="marq_f">look</span>""").motions.isEmpty())
        val box = render("""<span class="marq_f" style="position:relative">look</span>""").motions.values.single()
        // Halfway through, of a 1000 px chat: from -250 to 1150.
        val f = box.motion.frameAt(2100L, 100f, 20f, 1f, 1000f)
        assertEquals(450f, f.translationX, 1f)
        assertEquals(0f, f.translationY, 0.01f)
    }

    @Test fun eachLineIsABoxWithoutTheSpacesAtItsEnds() {
        val r = render("""say <span class="literal-shake">one<br>two </span>!""")
        assertEquals(listOf("one", "two"), r.motions.values.map { it.text.text })
        assertEquals("say one\ntwo !", r.movingText!!.text)
    }

    @Test fun emotesAndLinksGoInTheBoxAndStayTappable() {
        // (An emote's code turns into it with a space on each side, as on the website.)
        val r = render("""<span class="literal-shake">wow /pepe <a href="https://example.com/a">site</a></span>""")
        val box = r.motions.values.single()
        val moving = r.movingText!!
        assertTrue(box.text.getStringAnnotations(ChatHtml.EMOTE_TAG, 0, box.text.length).isNotEmpty())
        assertEquals("https://example.com/a", ChatHtml.linkAt(moving, moving.text.indexOf("site")))
        assertTrue(moving.getStringAnnotations(ChatHtml.EMOTE_TAG, 0, moving.length).isNotEmpty())
        // Nothing but a moving emote is still a message of emotes, shown big.
        assertEquals(1, render("""<span class="literal-shake"> /pepe </span>""").soloEmoteCount)
    }

    @Test fun nothingMovesWithoutTheChannelsTextStyles() {
        val plain = ChannelStyle.parse(css).effects
        val r = ChatHtml.render(
            raw = """<span class="literal-shake">calm</span>""", greentext = false, linkColor = Color.Unspecified,
            showImages = true, emotes = EmoteSet.EMPTY.withEffects(plain)
        )
        assertTrue(r.motions.isEmpty())
    }

    @Test fun movesAreKeptNearTheChat() {
        // A transform within reach of its own place (as an emote's is), an
        // offset within the chat's width and a half of it, never over 3x.
        val wild = ChannelStyle.parse(".far{display:inline-block;position:relative;left:900%;transform:translateX(90000px) scale(40)}")
            .effects.textLooks["far"]!!.motion!!.applying("inline-block", "relative")!!
        val f = wild.frameAt(0L, 100f, 20f, 1f, 1000f)
        assertEquals(1500f, f.translationX, 0.5f)
        assertEquals(3f, f.scaleX, 0.01f)
        val turnOnly = wild.copy(shifts = false).frameAt(0L, 100f, 20f, 1f, 1000f)
        assertEquals(400f, turnOnly.translationX, 0.5f)
    }
}
