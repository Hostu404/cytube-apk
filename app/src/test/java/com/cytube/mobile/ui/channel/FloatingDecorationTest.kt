package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.Floater
import com.cytube.mobile.net.Snowfall
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

/** Falling snow and the like, which a channel's CSS floats over the page:
 *  left out of the notice, where it would be a row of ❅ (the CSS is a real
 *  channel's, as written). */
class FloatingDecorationTest {

    private val css = """
        @keyframes snowflakes-fall {0% {top: -10%} 100% {top: 100%}}
        @keyframes snowflakes-shake { 0%, 100% { transform: translateX(0px) translateZ(0) rotate(25deg);} 50% { transform: translateX(80px) translateZ(0) rotate(-25deg);} }
        .snowflakes {overflow:hidden}
        .snowflake, .snowflake2, .snowflake3 { position: fixed; top: -10%; z-index: -1; user-select: none; cursor: default; animation: snowflakes-fall 16s infinite linear, snowflakes-shake 4s infinite ease-in-out; */ text-shadow: 0 0 12px rgba(234,255,253,0.75); */ }
        .snowflake:nth-of-type(1){left: 0.0%; animation-delay: 5.87s, 0.56s}
        .banner { position: fixed; bottom: 0; }
    """

    private fun notice(css: String, html: String) =
        ChatHtml.render(
            raw = html, greentext = false, linkColor = Color.Unspecified, showImages = false,
            emotes = EmoteSet.EMPTY.withEffects(ChannelStyle.parse(css).effects), dropImages = true
        ).text.text

    @Test fun snowIsLeftOutOfTheNotice() {
        assertEquals(setOf("snowflake", "snowflake2", "snowflake3"), ChannelStyle.parse(css).effects.floating)
        val html = "Welcome! <div class=\"snowflakes\" aria-hidden=\"true\">" +
            (1..5).joinToString("") { "<div class=\"snowflake\">❅</div><div class=\"snowflake2\">❆</div>" } +
            "</div>Be nice."
        // On a line of its own after the box they were in, as on the page.
        assertEquals("Welcome!\nBe nice.", notice(css, html))
        // Without the CSS that floats them, they're text like any other.
        assertEquals("Welcome!\n❅\nBe nice.", notice("", "Welcome! <div class=\"snowflake\">❅</div>Be nice."))
    }

    @Test fun aFixedBannerWithWordsInItStays() {
        assertEquals("Movie night at 8", notice(css, "<div class=\"banner\">Movie night at 8</div>"))
    }

    @Test fun howTheSnowFalls() {
        // As the CSS says: a 16 s fall, swaying 80 px and tilting 25 degrees
        // either way every 4 s.
        val floater = ChannelStyle.parse(css).floaters.getValue("snowflake")
        assertEquals(Floater(fallMs = 16_000L, swayPx = 80f, swayMs = 4_000L, tiltDeg = 25f), floater)
        assertEquals(floater, ChannelStyle.parse(css).floaters["snowflake3"])
    }

    @Test fun theNoticesFlakes() {
        val floaters = ChannelStyle.parse(css).floaters
        val html = "Hi <div class=\"snowflakes\" aria-hidden=\"true\">" +
            (1..40).joinToString("") { "<div class=\"snowflake\">❅</div><div class=\"snowflake2\">❆</div>" } + "</div>"
        val snow = Snowfall.from(html, floaters)!!
        // A light copy: a couple of dozen, of both kinds.
        assertEquals(Snowfall.MAX_FLAKES, snow.flakes.size)
        assertEquals(setOf("❅", "❆"), snow.flakes.toSet())
        // Only flakes that are text: no pictures, no boxes of them.
        assertNull(Snowfall.from("<div class=\"snowflake\"><img src=\"https://example.com/f.png\"></div>", floaters))
        assertNull(Snowfall.from("<p>No snow here</p>", floaters))
        assertNull(Snowfall.from(html, emptyMap()))
        val few = Snowfall.from("<div class=\"snowflake\">❄</div> <div class=\"snowflake\">\u202E❅</div>", floaters)!!
        assertEquals(listOf("❄", "❅"), few.flakes)
        assertTrue(few.floater.fallMs in 3_000L..60_000L)
    }
}
