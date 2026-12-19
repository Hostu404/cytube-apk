package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import com.cytube.mobile.net.ChannelStyle
import com.cytube.mobile.net.EmoteSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The channel notice shows its own pictures, as the website does, with the
 *  sizes its HTML gives them; chat still only links a stray picture. */
class NoticePicturesTest {
    private fun notice(html: String, css: String = "") = ChatHtml.render(
        raw = html, greentext = false, linkColor = Color.Unspecified, showImages = true,
        emotes = EmoteSet.EMPTY.withEffects(ChannelStyle.parse(css).effects), notice = true
    )

    @Test fun aPictureShowsWithItsSize() {
        val banner = "https://x.test/banner.png"
        val r = notice("""<center><img src="$banner" width="300" height="100px"></center> Welcome""")
        assertEquals(listOf(banner), r.imageUrls)
        assertEquals(ChatHtml.PictureSize(300f, 100f), r.pictureSizes[banner])
        // From its style too, and none where nothing says.
        val styled = notice("""<img src="https://x.test/a.png" style="width: 64px"><img src="https://x.test/b.png">""")
        assertEquals(ChatHtml.PictureSize(64f, null), styled.pictureSizes["https://x.test/a.png"])
        assertEquals(null, styled.pictureSizes["https://x.test/b.png"])
    }

    @Test fun inChatTheSamePictureIsOnlyALink() {
        val r = ChatHtml.render(
            raw = """<img src="https://x.test/banner.png">""", greentext = false,
            linkColor = Color.Unspecified, showImages = true
        )
        assertTrue(r.imageUrls.isEmpty())
        assertEquals("https://x.test/banner.png", r.text.text)
    }

    @Test fun oneThatCantBeLoadedLeavesItsWords() {
        val r = notice("""<img src="data:image/png;base64,AAAA" alt="Rules"> below""")
        assertTrue(r.imageUrls.isEmpty())
        assertEquals("Rules below", r.text.text)
    }

    @Test fun aWallOfPicturesStopsAtTheLimit() {
        val r = notice((1..200).joinToString("") { """<img src="https://x.test/$it.png">""" })
        assertEquals(150, r.imageUrls.size)
    }

    @Test fun snowStaysOutOfTheNotice() {
        val css = """
            @keyframes fall {from {top: -10%} to {top: 100%}}
            .snowflake {position: fixed; animation: fall 10s linear infinite}
        """
        val r = notice("""<div class="snowflake"><img src="https://x.test/flake.png"></div>Hello""", css)
        assertTrue(r.imageUrls.isEmpty())
        assertEquals("Hello", r.text.text)
    }
}
