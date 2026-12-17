package com.cytube.mobile.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTypesAndEmotesTest {

    @Test fun playerChoice() {
        assertEquals(MediaTypes.Player.NATIVE, MediaTypes.playerFor("fi", hasDirect = false))
        assertEquals(MediaTypes.Player.NATIVE, MediaTypes.playerFor("cm", hasDirect = true))
        val ytEmbed = "https://www.youtube.com/embed/x"
        assertEquals(
            "YouTube in the app's own player when that's in use",
            MediaTypes.Player.YOUTUBE,
            MediaTypes.playerFor("yt", hasDirect = false, embedPlayableSrc = ytEmbed, youTubeNative = true)
        )
        assertEquals(
            "otherwise in YouTube's own player",
            MediaTypes.Player.EMBED,
            MediaTypes.playerFor("yt", hasDirect = false, embedPlayableSrc = ytEmbed)
        )
        assertEquals(
            "and live always is",
            MediaTypes.Player.EMBED,
            MediaTypes.playerFor("yt", hasDirect = false, embedPlayableSrc = ytEmbed, isLive = true, youTubeNative = true)
        )
        assertEquals(MediaTypes.Player.GDRIVE, MediaTypes.playerFor("gd", hasDirect = false))
        assertEquals(MediaTypes.Player.STREAMABLE, MediaTypes.playerFor("sb", hasDirect = false))
        assertEquals(MediaTypes.Player.PEERTUBE, MediaTypes.playerFor("pt", hasDirect = false))
        assertEquals(MediaTypes.Player.EMBED, MediaTypes.playerFor("vi", hasDirect = false, embedPlayableSrc = "https://player.vimeo.com/video/1"))
        assertEquals(MediaTypes.Player.WEB, MediaTypes.playerFor("tw", hasDirect = false))
        // RTMP needs a Media3 extension the app doesn't include.
        assertEquals(MediaTypes.Player.WEB, MediaTypes.playerFor("rt", hasDirect = false))
    }

    @Test fun peertubeEmbedUrlRejectsSmuggledHosts() {
        assertEquals(
            "https://framatube.org/videos/embed/9c9de5e8-0a1e-484a-b099-e80766180a6d",
            MediaTypes.knownEmbedUrl("pt", "framatube.org;9c9de5e8-0a1e-484a-b099-e80766180a6d")
        )
        assertNull(MediaTypes.knownEmbedUrl("pt", "evil.example@framatube.org;abc"))
        assertNull(MediaTypes.knownEmbedUrl("pt", "framatube.org;abc/../x"))
        assertNull(MediaTypes.knownEmbedUrl("pt", "no-separator"))
    }

    // Nothing on the user's own network: no IP address, no local name.
    @Test fun peertubeEmbedUrlRejectsLocalHosts() {
        assertNull(MediaTypes.knownEmbedUrl("pt", "192.168.1.1;abc"))
        assertNull(MediaTypes.knownEmbedUrl("pt", "127.0.0.1;abc"))
        assertNull(MediaTypes.knownEmbedUrl("pt", "nas.local;abc"))
        assertNull(MediaTypes.knownEmbedUrl("pt", "router;abc"))
    }

    @Test fun whatAPersonalPickCanPlay() {
        assertTrue(MediaTypes.canResolveIndependently("yt"))
        assertTrue(MediaTypes.canResolveIndependently("fi"))
        assertFalse("custom manifests need the server's meta", MediaTypes.canResolveIndependently("cm"))
    }

    private val kappa = Emote("Kappa", "https://e.example/kappa.png", "(^|\\s)Kappa(?!\\S)")

    @Test fun emotesAreSubstitutedByWholeWord() {
        val set = EmoteSet.from(listOf(kappa))
        val out = set.apply("hello Kappa world NotKappa")
        assertTrue(out.contains("""<img class="channel-emote" title="Kappa" src="https://e.example/kappa.png">"""))
        assertTrue("partial words are left alone", out.endsWith(" NotKappa"))
        assertTrue(set.mightMatch("hello Kappa"))
        assertFalse(set.mightMatch("hello NotKappa"))
    }

    @Test fun emoteNamesWithSpacesAreMatchedAsAPhrase() {
        val spaced = Emote("big smile", "https://e.example/bs.png", "(^|\\s)big smile(?!\\S)")
        val set = EmoteSet.from(listOf(spaced))
        assertTrue(set.apply("so big smile ok").contains("title=\"big smile\""))
        assertFalse(set.mightMatch("big frown"))
    }

    // The server's pattern isn't run (see EmoteSet.spacedPattern), so one
    // that wouldn't even compile changes nothing: that emote works by its
    // name, and so does everything else.
    @Test fun aBrokenServerPatternChangesNothing() {
        val broken = Emote("bad one", "https://e.example/x.png", "(unclosed")
        val set = EmoteSet.from(listOf(broken, kappa))
        assertTrue(set.apply("Kappa").contains("title=\"Kappa\""))
        assertTrue(set.apply("a bad one").contains("title=\"bad one\""))
    }

    @Test fun emoteUpdatesReplaceByName() {
        val set = EmoteSet.from(listOf(kappa))
        val renamed = set.withRenamed("Kappa", Emote("KappaPride", kappa.image, ""))
        assertEquals(listOf("KappaPride"), renamed.all.map { it.name })
        assertTrue(set.withRemoved("Kappa").all.isEmpty())
    }

    @Test fun noEmotesMeansTextUntouched() =
        assertEquals("plain <b>text</b>", EmoteSet.EMPTY.apply("plain <b>text</b>"))
}
