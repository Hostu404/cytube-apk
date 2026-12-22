package com.cytube.mobile.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Links as people actually paste or share them, and what CyTube needs. */
class MediaLinkTest {

    private fun parsed(input: String): MediaLink.Parsed = MediaLink.parse(input).getOrThrow()
    private fun fails(input: String) = assertTrue("expected failure for $input", MediaLink.parse(input).isFailure)

    @Test fun youtubeWatch() =
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))

    @Test fun youtubeMobileWithExtraParams() =
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("https://m.youtube.com/watch?v=dQw4w9WgXcQ&t=42s"))

    @Test fun youtubeMusic() =
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("https://music.youtube.com/watch?v=dQw4w9WgXcQ&feature=share"))

    @Test fun youtuBeWithTrackingParam() =
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("https://youtu.be/dQw4w9WgXcQ?si=AbCdEf123"))

    @Test fun youtubeShorts() =
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("https://youtube.com/shorts/dQw4w9WgXcQ?feature=share"))

    @Test fun youtubeLiveAndEmbedPaths() {
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("https://www.youtube.com/live/dQw4w9WgXcQ?si=x"))
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ"))
    }

    @Test fun youtubePlaylist() =
        assertEquals(MediaLink.Parsed("yp", "PL1234567890"), parsed("https://www.youtube.com/playlist?list=PL1234567890"))

    @Test fun youtubeChannelPageIsRejected() = fails("https://www.youtube.com/@somechannel")

    @Test fun linkInsideSharedText() =
        assertEquals(
            MediaLink.Parsed("yt", "dQw4w9WgXcQ"),
            parsed("Never Gonna Give You Up https://youtu.be/dQw4w9WgXcQ?si=zz via the app")
        )

    @Test fun linkWithoutSchemeOrWrappedInPunctuation() {
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("youtu.be/dQw4w9WgXcQ"))
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("(https://youtu.be/dQw4w9WgXcQ)."))
    }

    @Test fun shorthand() = assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("yt:dQw4w9WgXcQ"))

    @Test fun vimeo() {
        assertEquals(MediaLink.Parsed("vi", "123456"), parsed("https://vimeo.com/123456"))
        assertEquals(MediaLink.Parsed("vi", "123456"), parsed("https://vimeo.com/channels/staffpicks/123456"))
        assertEquals(MediaLink.Parsed("vi", "123456"), parsed("https://player.vimeo.com/video/123456"))
    }

    @Test fun dailymotion() {
        assertEquals(MediaLink.Parsed("dm", "x7tgad0"), parsed("https://www.dailymotion.com/video/x7tgad0"))
        assertEquals(MediaLink.Parsed("dm", "x7tgad0"), parsed("https://dai.ly/x7tgad0"))
    }

    @Test fun soundcloudMobileBecomesDesktopUrl() =
        assertEquals(
            MediaLink.Parsed("sc", "https://soundcloud.com/artist/track"),
            parsed("https://m.soundcloud.com/artist/track")
        )

    @Test fun twitch() {
        assertEquals(MediaLink.Parsed("tw", "somestreamer"), parsed("https://www.twitch.tv/somestreamer"))
        assertEquals(MediaLink.Parsed("tv", "v123456"), parsed("https://www.twitch.tv/videos/123456"))
        assertEquals(MediaLink.Parsed("tc", "FunnyClipName"), parsed("https://clips.twitch.tv/FunnyClipName"))
    }

    @Test fun googleDrive() {
        assertEquals(MediaLink.Parsed("gd", "1AbC_dEf-123"), parsed("https://drive.google.com/file/d/1AbC_dEf-123/view?usp=sharing"))
        assertEquals(MediaLink.Parsed("gd", "1AbC_dEf-123"), parsed("https://drive.google.com/open?id=1AbC_dEf-123"))
    }

    @Test fun streamable() = assertEquals(MediaLink.Parsed("sb", "abc12"), parsed("https://streamable.com/abc12"))

    /** Shapes that used to come out as an id the server refuses: a trailing
     *  slash, an embed link, a Drive link with the account in it. */
    @Test fun trailingSlashesAndEmbedLinks() {
        assertEquals(MediaLink.Parsed("tv", "v123456"), parsed("https://www.twitch.tv/videos/123456/"))
        assertEquals(MediaLink.Parsed("tc", "FunnyClipName"), parsed("https://www.twitch.tv/somestreamer/clip/FunnyClipName/"))
        assertEquals(MediaLink.Parsed("tc", "FunnyClipName"), parsed("https://clips.twitch.tv/FunnyClipName/"))
        fails("https://www.twitch.tv/videos/")
        assertEquals(MediaLink.Parsed("dm", "x7tgad0"), parsed("https://www.dailymotion.com/embed/video/x7tgad0"))
        assertEquals(MediaLink.Parsed("sb", "abc12"), parsed("https://streamable.com/e/abc12"))
        assertEquals(MediaLink.Parsed("sb", "abc12"), parsed("https://streamable.com/abc12/"))
        assertEquals(MediaLink.Parsed("gd", "1AbC_dEf-123"), parsed("https://drive.google.com/file/u/0/d/1AbC_dEf-123/view"))
        // A Dailymotion title after the id is left in: the server drops it itself.
        assertEquals(MediaLink.Parsed("dm", "x7tgad0_some-title"), parsed("https://www.dailymotion.com/video/x7tgad0_some-title"))
    }

    @Test fun peertube() =
        assertEquals(
            MediaLink.Parsed("pt", "framatube.org;9c9de5e8-0a1e-484a-b099-e80766180a6d"),
            parsed("https://framatube.org/videos/watch/9c9de5e8-0a1e-484a-b099-e80766180a6d")
        )

    @Test fun streamsAndManifests() {
        assertEquals("hl", parsed("https://example.com/live/stream.m3u8").type)
        assertEquals("cm", parsed("https://example.com/manifest.json").type)
        assertEquals("rt", parsed("rtmp://example.com/live/key").type)
    }

    @Test fun rawFile() {
        val p = parsed("https://example.com/movies/film.mp4")
        assertEquals(MediaLink.Parsed("fi", "https://example.com/movies/film.mp4"), p)
        assertFalse(MediaLink.shouldFollowRedirects(p))
    }

    // File names as people have them, with characters that strictly should
    // have been escaped. A browser takes them, and so does the website; these
    // came out as "couldn't tell what kind of video that link is".
    @Test fun fileNamesWithBracketsAndStraySigns() {
        for (link in listOf(
            "https://example.com/Show%20[1080p].mp4",
            "https://example.com/a|b.mp4",
            "https://example.com/{x}.mp4",
            "https://example.com/100%.mp4",
            "https://example.com/film.mp4?x=[1]&y=2",
            "https://my_host.example/film.mp4",
            "https://bücher.example/film.mp4"
        )) {
            val p = parsed(link)
            // As it was pasted, which is what the website sends.
            assertEquals(MediaLink.Parsed("fi", link), p)
            assertFalse(link, MediaLink.shouldFollowRedirects(p))
        }
        assertEquals("hl", parsed("https://example.com/live[1].m3u8").type)
        assertEquals("cm", parsed("https://example.com/show[1].json?v=2").type)
        assertEquals("rt", parsed("rtmp://example.com/live/key[1]").type)
    }

    @Test fun strayCharactersElsewhereInAKnownLink() {
        assertEquals(MediaLink.Parsed("yt", "dQw4w9WgXcQ"), parsed("https://www.youtube.com/watch?v=dQw4w9WgXcQ&title=[a]|b"))
        assertEquals(MediaLink.Parsed("gd", "1AbC_dEf-123"), parsed("https://drive.google.com/file/d/1AbC_dEf-123/view?name={x}#a?b"))
        // PeerTube's id has the host in it: as a browser gives it.
        assertEquals(
            MediaLink.Parsed("pt", "xn--bcher-kva.example;abcdefghijklmnopqrstuv"),
            parsed("https://bücher.example/w/abcdefghijklmnopqrstuv")
        )
    }

    @Test fun whatIsNoAddressIsStillRefused() {
        fails("https://")
        fails("https://%/film.mp4")
        fails("just some words")
        fails("mailto:someone@example.com")
    }

    @Test fun shortLinkIsFollowed() {
        val p = parsed("https://t.co/AbC123xyz")
        assertEquals("fi", p.type)
        assertTrue(MediaLink.shouldFollowRedirects(p))
    }

    @Test fun recognisedLinkIsNotFollowed() =
        assertFalse(MediaLink.shouldFollowRedirects(parsed("https://youtu.be/dQw4w9WgXcQ")))

    @Test fun emptyInputFails() {
        fails("")
        fails("   ")
    }

    @Test fun aStrayPercentSignIsNotACrash() {
        // URLDecoder throws on an incomplete escape; parse must not.
        assertTrue(MediaLink.parse("https://youtube.com/watch?v=abc%").isFailure)
        assertTrue(MediaLink.parse("https://www.youtube.com/watch?v=%zz").isFailure)
    }
}
