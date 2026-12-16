package com.cytube.mobile.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class YouTubeClientsTest {

    private val visionos = """
        {"name": "VISIONOS", "id": 101, "version": "1.02",
         "userAgent": "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Safari/605.1.15",
         "context": {"deviceMake": "Apple", "deviceModel": "RealityDevice17,1", "osName": "visionOS", "osVersion": "26.5.23O471"}}
    """.trimIndent()

    private fun file(clients: String = visionos, enabled: String = "true") =
        """{"_how": "notes", "enabled": $enabled, "from": "yt-dlp 2026.12.12", "clients": [$clients]}"""

    @Test fun readsTheFileTheWorkflowWrites() {
        val settings = YouTubeClients.parse(file())
        assertNotNull(settings)
        settings!!
        assertTrue(settings.usable)
        assertEquals(YouTubeClients.BUILT_IN, settings)
    }

    @Test fun theFileInTheRepoChecksOut() {
        val text = File("../youtube-clients.json").readText()
        assertNotNull("youtube-clients.json at the repo's root", YouTubeClients.parse(text))
    }

    @Test fun offIsOff() {
        assertFalse(YouTubeClients.parse(file(enabled = "false"))!!.usable)
        assertFalse(YouTubeClients.parse(file(clients = ""))!!.usable)
        assertTrue("on unless it says", YouTubeClients.parse("""{"clients": [$visionos]}""")!!.usable)
        assertFalse(YouTubeClients.BUILT_IN.clients.isEmpty())
    }

    @Test fun anythingOutOfPlaceAndTheWholeFileIsIgnored() {
        fun bad(why: String, text: String) = assertNull(why, YouTubeClients.parse(text))
        bad("not JSON", "<html>")
        bad("enabled as a string", file(enabled = "\"yes\""))
        bad("clients not a list", """{"clients": {}}""")
        bad("lower-case name", file(visionos.replace("\"VISIONOS\"", "\"visionos\"")))
        bad("number as a string", file(visionos.replace("101", "\"101\"")))
        bad("number out of range", file(visionos.replace("101", "1001")))
        bad("odd version", file(visionos.replace("\"1.02\"", "\"1.02 beta\"")))
        bad("line break in the user agent", file(visionos.replace("Mozilla/5.0", "Mozilla/5.0\\r\\nX-Evil: 1")))
        bad("a context value the app sets itself", file(visionos.replace("\"deviceMake\"", "\"clientName\"")))
        bad("a nested context value", file(visionos.replace("\"Apple\"", "{\"a\": 1}")))
        bad("an over-long context value", file(visionos.replace("\"Apple\"", "\"${"A".repeat(121)}\"")))
        bad("too many clients", file(List(6) { visionos }.joinToString(",")))
        bad("a client that isn't an object", file("\"VISIONOS\""))
    }

    @Test fun androidClientsNumbersComeThrough() {
        val android = """
            {"name": "ANDROID_VR", "id": 28, "version": "1.65.10", "userAgent": "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L) gzip",
             "context": {"deviceMake": "Oculus", "androidSdkVersion": 32}}
        """.trimIndent()
        val client = YouTubeClients.parse(file(android))!!.clients.single()
        assertEquals(32, client.context["androidSdkVersion"])
        assertEquals(28, client.id)
    }
}
