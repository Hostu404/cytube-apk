package com.cytube.mobile.player

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeSessionTest {

    private val youtube = "https://www.youtube.com/youtubei/v1/player".toHttpUrl()

    @After fun clean() = YouTubeSession.forget()

    private fun page(text: String) = Buffer().writeUtf8(text)

    @Test fun findsTheVisitorIdInThePage() {
        val head = "<html><head><script>ytcfg.set({\"INNERTUBE_API_VERSION\":\"v1\",\"VISITOR_DATA\":\"CgtXd3k%3D\",\"HL\":\"en\"});"
        assertEquals("CgtXd3k%3D", YouTubeSession.visitorIdIn(page(head + "x".repeat(10_000))))
        assertEquals("as the page's JSON escapes it", "Cgt=",
            YouTubeSession.visitorIdIn(page("ytcfg.set({\"VISITOR_DATA\":\"Cgt\\u003d\"})")))
        assertNull(YouTubeSession.visitorIdIn(page("<html>no config here</html>")))
        assertNull("not finished", YouTubeSession.visitorIdIn(page("{\"VISITOR_DATA\":\"Cgt")))
    }

    @Test fun readsThePageOnlyAsFarAsTheVisitorId() {
        val source = page("{\"VISITOR_DATA\":\"abc\"}" + "rest of the page")
        YouTubeSession.visitorIdIn(source)
        assertEquals("\"}rest of the page", source.readUtf8())
    }

    @Test fun keepsYouTubesCookiesForYouTubeOnly() {
        val jar = YouTubeSession.cookies
        jar.saveFromResponse(youtube, listOf(Cookie.parse(youtube, "VISITOR_INFO1_LIVE=abc; Domain=.youtube.com; Path=/; Secure")!!))
        val elsewhere = "https://www.example.com/".toHttpUrl()
        jar.saveFromResponse(elsewhere, listOf(Cookie.parse(elsewhere, "tracker=1; Path=/")!!))

        val sent = jar.loadForRequest(youtube).associate { it.name to it.value }
        assertEquals("abc", sent["VISITOR_INFO1_LIVE"])
        assertEquals("yt-dlp's consent cookie", "CAI", sent["SOCS"])
        assertFalse(sent.containsKey("tracker"))
        assertTrue(jar.loadForRequest("https://rr1---sn-abc.googlevideo.com/videoplayback".toHttpUrl()).isEmpty())
        assertTrue(jar.loadForRequest(elsewhere).isEmpty())

        YouTubeSession.forget()
        assertEquals(listOf("SOCS"), jar.loadForRequest(youtube).map { it.name })
    }

    @Test fun aConsentCookieThatSaysNoGivesWay() {
        val jar = YouTubeSession.cookies
        jar.saveFromResponse(youtube, listOf(Cookie.parse(youtube, "SOCS=CAAaBgiA; Domain=.youtube.com; Path=/; Secure")!!))
        assertEquals(listOf("CAI"), jar.loadForRequest(youtube).filter { it.name == "SOCS" }.map { it.value })
        jar.saveFromResponse(youtube, listOf(Cookie.parse(youtube, "SOCS=CAISEwgD; Domain=.youtube.com; Path=/; Secure")!!))
        assertEquals(listOf("CAISEwgD"), jar.loadForRequest(youtube).filter { it.name == "SOCS" }.map { it.value })
    }

    @Test fun knowsABotCheckWhenItSeesOne() {
        assertTrue(YouTubeResolver.isBotCheck(YouTubeResolver.NotPlayable("LOGIN_REQUIRED", "Sign in to confirm you’re not a bot")))
        assertFalse(YouTubeResolver.isBotCheck(YouTubeResolver.NotPlayable("LOGIN_REQUIRED", "Sign in to confirm your age")))
        assertFalse(YouTubeResolver.isBotCheck(YouTubeResolver.NotPlayable("UNPLAYABLE", "")))
        assertFalse(YouTubeResolver.isBotCheck(IllegalStateException("HTTP 429")))
        assertFalse(YouTubeResolver.isBotCheck(null))
    }
}
