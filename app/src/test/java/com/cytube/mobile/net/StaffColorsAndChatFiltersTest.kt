package com.cytube.mobile.net

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Staff name colours and colour filters over the chat, read from channel
 *  CSS as the website (cytu.be, its default slate theme) shows them. */
class StaffColorsAndChatFiltersTest {

    // ---- staff name colours ----

    @Test fun cytubesOwnColoursWhenTheChannelSetsNone() {
        val c = ChannelStyle.parse("").nameColors
        assertEquals(0xFFCC0000.toInt(), c.websiteColor(255.0))
        assertEquals(0xFFFF9900.toInt(), c.websiteColor(10.0))
        assertEquals(0xFFFF9900.toInt(), c.websiteColor(3.0))
        assertEquals(0xFF00AA00.toInt(), c.websiteColor(2.0))
        assertEquals(0xFF888888.toInt(), c.websiteColor(0.0))
        assertNull(c.websiteColor(1.0))
        assertNull(c.websiteColor(1.5))
    }

    @Test fun theChannelsColourShowsWhereItWinsOverCytubes() {
        val c = ChannelStyle.parse(
            """
            .userlist_op {color: #123456}
            .userlist_owner {color: #abcdef !important}
            span.userlist_siteadmin { color: #ff00ff ! important }
            .userlist_guest .username {color: #00ffff}
            """
        ).nameColors
        // CyTube's own is !important, so a plain one doesn't show.
        assertEquals(0xFF00AA00.toInt(), c.websiteColor(2.0))
        assertEquals(0xFFABCDEF.toInt(), c.websiteColor(10.0))
        assertEquals(0xFFFF00FF.toInt(), c.websiteColor(255.0))
        // Set on the name itself, it shows without.
        assertEquals(0xFF00FFFF.toInt(), c.websiteColor(0.0))
        // What was read is all still there.
        assertEquals(0xFF123456.toInt(), c.ownForRank(2.0))
    }

    @Test fun aLaterPlainColourDoesntUndoAnImportantOne() {
        val c = ChannelStyle.parse(
            """
            .userlist_op {color: #ff0000 !important}
            .userlist_op {color: #0000ff}
            #userlist .userlist_owner {color: #00ff00 !important}
            """
        ).nameColors
        assertEquals(0xFFFF0000.toInt(), c.websiteColor(2.0))
        assertEquals(0xFF00FF00.toInt(), c.websiteColor(4.0))
    }

    @Test fun linkedStylesheetsColoursTogetherTheChannelsOwnLast() {
        val linked = ChannelStyle.parse(
            ".userlist_op {color: #ff0000 !important} .userlist_owner {color: #0000ff !important} .userlist_item {color: #111111}"
        ).nameColors
        val own = ChannelStyle.parse(".userlist_op {color: #00ff00 !important} .userlist_owner {color: #ffffff}").nameColors
        val all = NameColors.NONE.then(linked).then(own)
        assertEquals(0xFF00FF00.toInt(), all.websiteColor(2.0))
        assertEquals(0xFF0000FF.toInt(), all.websiteColor(4.0))
        assertEquals(0xFF111111.toInt(), all.everyone)
    }

    @Test fun modFlairReadFromMessages() {
        fun flair(json: String) = ChatMessage.from(JSONObject(json)).modFlair
        assertEquals(2.0, flair("""{"username":"mod","msg":"hi","meta":{"modflair":2}}""")!!, 0.0)
        assertEquals(10.0, flair("""{"username":"own","msg":"hi","meta":{"modflair":10}}""")!!, 0.0)
        assertNull(flair("""{"username":"a","msg":"hi","meta":{}}"""))
        assertNull(flair("""{"username":"a","msg":"hi","meta":{"modflair":0}}"""))
        assertNull(flair("""{"username":"a","msg":"hi","meta":{"modflair":"x"}}"""))
        assertNull(flair("""{"username":"a","msg":"hi"}"""))
    }

    @Test fun importanceAsCssReadsIt() {
        val (decls, important) = declarationsAndImportance("color: red ! IMPORTANT; color: blue; filter: none")
        assertEquals("red", decls["color"])
        assertEquals(setOf("color"), important)
        assertEquals("none", decls["filter"])
        assertEquals("red", declarations("color: red!important")["color"])
    }

    // ---- colour filters over the chat ----

    private fun filters(vararg sheets: String) = ChatFilters.of(sheets.map { ChannelStyle.parse(it).pageFilters })

    /** [m] applied to an RGB colour (0..255). */
    private fun through(m: List<Float>, r: Float, g: Float, b: Float) = FloatArray(3) { row ->
        m[row * 5] * r + m[row * 5 + 1] * g + m[row * 5 + 2] * b + m[row * 5 + 4]
    }

    private fun assertGrey(m: List<Float>?, why: String = "") {
        assertNotNull(why, m)
        for ((r, g, b) in listOf(Triple(255f, 0f, 0f), Triple(0f, 200f, 50f), Triple(20f, 30f, 240f))) {
            val out = through(m!!, r, g, b)
            assertEquals(why, out[0], out[1], 0.01f)
            assertEquals(why, out[1], out[2], 0.01f)
        }
    }

    @Test fun theWholePageGoingBlackAndWhite() {
        for (css in listOf(
            "body {filter: grayscale(100%)}",
            "html {-webkit-filter: grayscale(1); filter: grayscale(1)}",
            ":root {filter: saturate(0)}",
            "* {filter: grayscale()}",
            "#wrap, #mainpage {filter: grayscale(1)}",
            "#main.row {filter: grayscale(1)}",
            "body > #wrap {filter: grayscale(1)}",
            "section#mainpage .container {filter: grayscale(1) !important}"
        )) {
            val f = filters(css)
            assertGrey(f.messages, css)
            assertGrey(f.userList, css)
        }
    }

    @Test fun justTheChatOrJustTheUserList() {
        for (css in listOf(
            "#messagebuffer {filter: grayscale(1)}",
            "#chatwrap #messagebuffer {filter: grayscale(1)}",
            "div[class^='chat-msg-'] {filter: grayscale(1)}",
            "#messagebuffer > div {filter: grayscale(1)}",
            "#messagebuffer span {filter: grayscale(1)}",
            "[class*=\"chat-msg\"] {filter: grayscale(1)}",
            ".linewrap {filter: grayscale(1)}"
        )) {
            val f = filters(css)
            assertGrey(f.messages, css)
            assertNull(css, f.userList)
        }
        val chatwrap = filters("#chatwrap {filter: grayscale(1)}")
        assertGrey(chatwrap.messages)
        assertGrey(chatwrap.userList)
        val list = filters("#userlist {filter: grayscale(1)}")
        assertNull(list.messages)
        assertGrey(list.userList)
    }

    @Test fun rulesThatDontReachEveryonesChatLeaveItAlone() {
        for (css in listOf(
            "#videowrap {filter: grayscale(1)}",
            "video, iframe {filter: grayscale(1)}",
            ".chat-msg-Bob {filter: grayscale(1)}",
            "div[class^=\"chat-msg-Bob\"] {filter: grayscale(1)}",
            "body.bw #messagebuffer {filter: grayscale(1)}",
            "#messagebuffer:hover {filter: grayscale(1)}",
            "#messagebuffer img {filter: grayscale(1)}",
            "#chatheader + #messagebuffer {filter: grayscale(1)}",
            ".timestamp {filter: grayscale(1)}",
            "body::after {filter: grayscale(1)}",
            "#MessageBuffer {filter: grayscale(1)}",
            "@media (max-width: 1px) { body {filter: grayscale(1)} }",
            "body {filter: grayscale}",
            "body {filter: grayscle(1)}"
        )) {
            assertEquals(css, ChatFilters.NONE, filters(css))
        }
    }

    @Test fun andBackAgain() {
        // The rule taken out again: the CSS sent next hasn't got it.
        assertEquals(ChatFilters.NONE, filters(""))
        assertEquals(ChatFilters.NONE, filters("body {filter: grayscale(1)} body {filter: none}"))
        assertEquals(
            ChatFilters.NONE,
            filters("#messagebuffer {filter: grayscale(1)} #chatwrap #messagebuffer {filter: initial}")
        )
        // But not by a weaker rule, as on the page.
        assertGrey(filters("#messagebuffer {filter: grayscale(1)} div {filter: none}").messages)
        assertGrey(filters("body {filter: grayscale(1) !important} body {filter: none}").messages)
        // The page's filter still applies with none on the chat itself.
        assertGrey(filters("body {filter: grayscale(1)} #messagebuffer {filter: none}").messages)
    }

    @Test fun stylesheetsTogetherTheChannelsOwnLast() {
        assertGrey(filters("body {filter: grayscale(1)}", "").messages)
        assertEquals(ChatFilters.NONE, filters("body {filter: grayscale(1)}", "body {filter: none}"))
        assertGrey(filters("body {filter: grayscale(1) !important}", "body {filter: none}").messages)
    }

    @Test fun onlyColourIsMirroredAndNothingIsLoaded() {
        // What could hide the chat, or load something, does nothing.
        assertEquals(
            ChatFilters.NONE,
            filters("body {filter: blur(5px) brightness(0) opacity(0) contrast(0) invert(1) url(https://example.com/f.svg#x)}")
        )
        // Mixed in with colour, the colour is still mirrored.
        assertGrey(filters("body {filter: blur(4px) grayscale(1) brightness(0)}").messages)
        // Sepia is colour too: white goes warm.
        val warm = through(filters("#messagebuffer {filter: sepia(1)}").messages!!, 255f, 255f, 255f)
        assertTrue(warm[0] > warm[2])
        // Nothing the renderer can't use.
        for (css in listOf(
            "body {filter: saturate(1e999)}", "body {filter: hue-rotate(1e999deg)}",
            "body {filter: grayscale(-5)}", "body {filter: sepia(1e999%)}"
        )) {
            filters(css).messages?.let { m -> assertTrue(css, m.size == 20 && m.all { it.isFinite() }) }
        }
        assertEquals(ChatFilters.NONE, filters("body {filter: grayscale(0)}"))
    }

    @Test(timeout = 5_000)
    fun selectorsMadeToBeSlowStillReadFast() {
        val divs = (1..12).joinToString(" ") { "div" }
        val css = buildString {
            repeat(3_000) { append("$divs, * * * #messagebuffer, :root:root:root {filter: grayscale(1)}\n") }
        }
        assertGrey(filters(css).messages)
    }
}
