package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.DirectSource
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which file an item starts on when the session is held to a quality. */
class StartQualityTest {

    private fun source(quality: String, type: String = "video/mp4") =
        DirectSource(link = "https://example.com/$quality", contentType = type, quality = quality)

    private fun start(cap: Int, vararg qualities: String): String {
        val sources = qualities.map { source(it) }
        return sources[StartQuality.underCap(sources, cap)].quality
    }

    @Test fun theBestOneThatFits() {
        assertEquals("720", start(720, "1080", "720", "480"))
        assertEquals("480", start(540, "1080", "720", "480", "360"))
        assertEquals("1080", start(2160, "1080", "720"))
    }

    // Everything on offer is above what the session is held to: the lowest,
    // where it used to start on the very highest.
    @Test fun theLowestWhenNoneFits() {
        assertEquals("1080", start(720, "2160", "1080"))
        assertEquals("720", start(360, "2160", "1440", "1080", "720"))
    }

    @Test fun nothingPlaysFlv() {
        val sources = listOf(source("720"), source("240", "video/flv"))
        assertEquals(0, StartQuality.underCap(sources, 360))
        assertEquals(0, StartQuality.underCap(listOf(source("240", "video/flv")), 360))
    }

    // One that isn't a number can't be judged: not chosen while there's one
    // that can.
    @Test fun aQualityThatIsNoNumber() {
        assertEquals("480", start(720, "source", "480"))
        assertEquals("1080", start(720, "1080", "source"))
        assertEquals("source", start(720, "source"))
        assertEquals(0, StartQuality.underCap(emptyList(), 720))
    }
}
