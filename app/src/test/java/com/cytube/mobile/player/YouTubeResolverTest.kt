package com.cytube.mobile.player

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class YouTubeResolverTest {

    private val hls = "https://manifest.googlevideo.com/api/manifest/hls_variant/expire/1797452159/id/750c38c3d5a05dc4/" +
        "source/youtube/demuxed/1/maudio/1/itag/0/playlist_type/DVR/sig/AE0s/file/index.m3u8"

    private fun answer(status: String = "OK", reason: String? = null, url: String? = hls, live: Boolean = false): String {
        val json = JSONObject()
            .put("playabilityStatus", JSONObject().put("status", status).apply { if (reason != null) put("reason", reason) })
            .put("videoDetails", JSONObject().put("videoId", "dQw4w9WgXcQ").put("isLive", live))
        if (url != null) json.put("streamingData", JSONObject().put("hlsManifestUrl", url))
        return json.toString()
    }

    private fun why(body: String): String = try {
        YouTubeResolver.hlsUrl(body)
        fail("expected no stream from $body")
        ""
    } catch (e: IllegalStateException) {
        e.message.orEmpty()
    }

    @Test fun findsTheHlsStream() {
        assertEquals(hls, YouTubeResolver.hlsUrl(answer()))
    }

    @Test fun saysWhyThereIsntOne() {
        assertEquals("LOGIN_REQUIRED: Sign in to confirm you're not a bot",
            why(answer("LOGIN_REQUIRED", "Sign in to confirm you're not a bot", url = null)))
        assertEquals("UNPLAYABLE", why(answer("UNPLAYABLE", url = null)))
        assertEquals("live", why(answer(live = true)))
        assertEquals("no HLS stream", why(answer(url = null)))
        assertEquals("not an answer from the player API", why("<html><title>Sorry...</title></html>"))
        assertTrue(why(answer(url = "https://evil.example.com/index.m3u8")).startsWith("HLS stream on an unexpected host"))
        assertTrue(why(answer(url = "https://googlevideo.com.evil.example/index.m3u8")).startsWith("HLS stream on an unexpected host"))
        assertTrue(why(answer(url = hls.replace("https://", "http://"))).startsWith("HLS stream on an unexpected host"))
        assertEquals("HLS stream needs YouTube's JavaScript", why(answer(url = hls.replace("/itag/0/", "/n/AbCdEf/itag/0/"))))
    }

    @Test fun asksAsTheClient() {
        val client = YouTubeClients.BUILT_IN.clients.first()
        val body = JSONObject(YouTubeResolver.requestBody(client, "dQw4w9WgXcQ"))
        val sent = body.getJSONObject("context").getJSONObject("client")
        assertEquals("VISIONOS", sent.getString("clientName"))
        assertEquals("1.02", sent.getString("clientVersion"))
        assertEquals(client.userAgent, sent.getString("userAgent"))
        assertEquals("RealityDevice17,1", sent.getString("deviceModel"))
        assertEquals("en", sent.getString("hl"))
        assertEquals("UTC", sent.getString("timeZone"))
        assertEquals(0, sent.getInt("utcOffsetMinutes"))
        assertEquals("dQw4w9WgXcQ", body.getString("videoId"))
        assertTrue(body.getBoolean("contentCheckOk") && body.getBoolean("racyCheckOk"))
        assertEquals("HTML5_PREF_WANTS",
            body.getJSONObject("playbackContext").getJSONObject("contentPlaybackContext").getString("html5Preference"))
    }

    private fun withCaptions(vararg tracks: JSONObject) = JSONObject(answer())
        .put("captions", JSONObject().put("playerCaptionsTracklistRenderer",
            JSONObject().put("captionTracks", org.json.JSONArray(tracks.toList()))))
        .toString()

    private fun track(lang: String, auto: Boolean = false, extra: String = "") = JSONObject()
        .put("baseUrl", "https://www.youtube.com/api/timedtext?v=dQw4w9WgXcQ&lang=$lang&sig=AB12&fmt=srv3$extra")
        .put("languageCode", lang)
        .apply { if (auto) put("kind", "asr") }

    @Test fun offersCaptionsInThePhonesLanguageAndEnglish() {
        val saved = java.util.Locale.getDefault()
        java.util.Locale.setDefault(java.util.Locale.ENGLISH)
        try {
            val body = withCaptions(
                track("de", auto = true), track("fr"), track("en", auto = true), track("en"),
                track("es", extra = "&exp=xpe"),                                   // needs a token
                JSONObject().put("baseUrl", "https://evil.example.com/timedtext?lang=fr").put("languageCode", "fr")
            )
            val english = YouTubeResolver.captionTracks(body, "en")
            assertEquals(listOf("English", "English (auto-generated)"), english.map { it.name })
            assertTrue(english.all { it.contentType == "text/vtt" && it.url.contains("fmt=vtt") && !it.url.contains("srv3") })
            assertTrue(english.all { it.url.startsWith("https://www.youtube.com/api/timedtext?") && !it.isDefault })

            val french = YouTubeResolver.captionTracks(body, "fr")
            assertEquals("the phone's language first, written before automatic",
                listOf("French", "English", "English (auto-generated)"), french.map { it.name })

            val spanish = YouTubeResolver.captionTracks(withCaptions(track("es", extra = "&exp=xpe"), track("de"), track("ja"), track("ko")), "es")
            assertEquals("neither: the first couple", listOf("German", "Japanese"), spanish.map { it.name })

            assertTrue(YouTubeResolver.captionTracks(answer(), "en").isEmpty())
        } finally {
            java.util.Locale.setDefault(saved)
        }
    }

    @Test fun knowsWhenTheStreamHasCaptionsOfItsOwn() {
        assertTrue(YouTubeResolver.hasCaptions("#EXTM3U\n#EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID=\"subs\",NAME=\"English\",URI=\"x\"\n"))
        assertTrue(YouTubeResolver.hasCaptions("#EXT-X-MEDIA:TYPE=CLOSED-CAPTIONS,GROUP-ID=\"cc\",INSTREAM-ID=\"CC1\""))
        assertFalse(YouTubeResolver.hasCaptions("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1,CLOSED-CAPTIONS=NONE\nindex.m3u8\n"))
    }

    @Test fun refusesABadVideoIdWithoutAsking() = runBlocking {
        val result = YouTubeResolver.resolve(OkHttpClient(), "not a video id")
        assertTrue(result.isFailure)
    }

    private companion object {
        /** The resolver's clock, shared by every test (JUnit makes a new instance for each). */
        var now = 0L
    }

    @Before fun freshClock() {
        // Well past any pause an earlier test left behind (the resolver is one for the app).
        now += 10 * YouTubeResolver.PAUSE_MS
        YouTubeResolver.clock = { now }
        YouTubeResolver.worked()
    }

    @Test fun givesUpForAnHourAfterThreeFailuresRunning() {
        assertTrue(YouTubeResolver.inUse())
        repeat(YouTubeResolver.GIVE_UP_AFTER - 1) { YouTubeResolver.failed() }
        assertTrue("not yet", YouTubeResolver.inUse())
        YouTubeResolver.worked()
        repeat(YouTubeResolver.GIVE_UP_AFTER - 1) { YouTubeResolver.failed() }
        assertTrue("one that worked starts the count again", YouTubeResolver.inUse())
        YouTubeResolver.failed()
        assertFalse("three running", YouTubeResolver.inUse())
        now += YouTubeResolver.PAUSE_MS - 1
        assertFalse(YouTubeResolver.inUse())
        now += 1
        assertTrue("an hour later it's tried again", YouTubeResolver.inUse())
    }
}
