package com.cytube.mobile.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A channel's stylesheets read as one, as the page has them: what two
 *  sheets say about the same thing adds up (the rules are v4c's own). */
class ChannelPageStyleTest {

    private val v4cScriptCss =
        ".chat-msg-v4cbot .username,.userlist-v4cbot{color:#6dff8d !important;text-shadow:3px 3px 2px #804fd7 !important}" +
            "#messagebuffer .chat-msg-v4cbot .username{font-size:.8em !important}"
    private val v4cOwnCss =
        "#messagebuffer .chat-msg-v4cbot .username, #messagebuffer .chat-msg-Bogdabot .username {font-size: .8em!important;}"

    private fun page(vararg sheets: Pair<String, String>) =
        ChannelStyle.parsePage(sheets.toList(), "https://cytu.be/r/test")

    @Test fun aNameStyledInTwoSheetsKeepsBoth() {
        val style = page(v4cScriptCss to "https://v4c.xyz/v4c/v4c-script/v4c-script-release.css", v4cOwnCss to "https://cytu.be/r/v4c")
        // Its colour and glow from one, its size from the other: in chat as
        // in the user list.
        val chat = style.nameFlairs.forName("v4cbot")!!.look!!
        assertEquals(0xFF6DFF8D.toInt(), chat.color)
        assertEquals(TextShadow(0xFF804FD7.toInt(), 3f, 3f, 2f), chat.shadow)
        assertEquals(0.8f, chat.scale!!, 0.001f)
        assertEquals(0xFF6DFF8D.toInt(), style.userListFlairs.forName("v4cbot")!!.look!!.color)
    }

    @Test fun textStylesAddUpAndTheLaterWins() {
        val style = page(
            ".redtext {color: red} .z {color: red}" to "https://example.com/a.css",
            ".redtext {font-weight: bold} .z {color: blue}" to "https://cytu.be/r/test"
        )
        val red = style.effects.textLooks.getValue("redtext")
        assertEquals(0xFFFF0000.toInt(), red.color)
        assertEquals(true, red.bold)
        assertEquals(0xFF0000FF.toInt(), style.effects.textLooks.getValue("z").color)
    }

    @Test fun anEmoteEffectTweakedInAnotherSheet() {
        val style = page(
            (".humanbean img { animation: realHero linear 1000ms; animation-iteration-count: infinite; }" +
                "@keyframes realHero { 0% { transform: scaleX(-1); } 50% { transform: scaleX(1); } 100% { transform: scaleX(1); } }") to
                "https://resources.example/anim.css",
            ".humanbean img {animation-timing-function: steps(1) !important;}" to "https://cytu.be/r/test"
        )
        val anim = style.effects.classFx.getValue("humanbean").target.animation!!
        assertTrue(anim.timing is CssTiming.Steps)
        assertTrue(anim.isInfinite)
    }

    @Test fun eachSheetsAddressesAreItsOwn() {
        val style = page(
            ".chat-msg-Bob .username::after {content: url(img/cake.png)}" to "https://example.com/css/site.css",
            ".chat-msg-Ann .username::after {content: url(/img/hat.png)}" to "https://cytu.be/r/test"
        )
        assertEquals(listOf(FlairPart.Picture("https://example.com/css/img/cake.png")), style.nameFlairs.forName("Bob")!!.after)
        assertEquals(listOf(FlairPart.Picture("https://cytu.be/img/hat.png")), style.nameFlairs.forName("Ann")!!.after)
    }

    @Test fun howeverAnAddressIsWritten() {
        fun picture(written: String) =
            page("body {background-image: $written}" to "https://example.com/css/site.css").pageBackground?.url
        for (written in listOf("url(img/b.png)", "url( img/b.png )", "url('img/b.png')", "url( \"img/b.png\" )", "URL('./img/b.png')")) {
            assertEquals(written, "https://example.com/css/img/b.png", picture(written))
        }
        // Quotes allow brackets in it.
        assertEquals("https://example.com/css/b_(1).png", picture("url('b_(1).png')"))
        assertNull(picture("url()"))
        assertNull(picture("url(\"\")"))
    }

    // Addresses left open, by the hundred thousand: in a linked sheet, whose
    // addresses are made absolute first, and in the channel's own CSS, where
    // each value is read by itself. Going back over them from every place one
    // could end took longer than anyone would wait.
    @Test(timeout = 5_000)
    fun addressesMadeToBeSlowStillReadFast() {
        for (junk in listOf("url(".repeat(45_000), "url(" + " ".repeat(180_000) + "x", "url('".repeat(36_000))) {
            page(".x {color: red} $junk" to "https://example.com/css/site.css")
        }
        page("body {background: url(${" ".repeat(980)}x}\n".repeat(180) to "https://cytu.be/r/test")
    }

    @Test fun aBrokenSheetDoesntSwallowTheNext() {
        val style = page(
            ".x {color: red} /* never closed" to "https://example.com/a.css",
            ".y {color: blue" to "https://example.com/b.css",
            ".w {color: lime}" to "https://cytu.be/r/test"
        )
        assertEquals(0xFFFF0000.toInt(), style.effects.textLooks.getValue("x").color)
        assertEquals(0xFF0000FF.toInt(), style.effects.textLooks.getValue("y").color)
        assertEquals(0xFF00FF00.toInt(), style.effects.textLooks.getValue("w").color)
    }

    @Test fun anImportantRuleIsntUndoneByALaterPlainOne() {
        val style = ChannelStyle.parse(
            """
            .redtext {color: #ff0000 !important} .redtext {color: #0000ff; font-weight: bold}
            [title="/x"] {display: none}
            [title="/x"] + .channel-emote {transform: rotate(90deg) !important}
            [title="/x"] + .channel-emote {transform: scaleX(-1)}
            .chat-msg-Bob .username {color: #00ff00 !important} .chat-msg-Bob .username {color: #ff0000}
            .chat-msg-Bob {color: #00ffff !important} .chat-msg-Bob {color: #ff00ff}
            .dogflip img {transform: scaleX(-1) !important} .dogflip img {transform: rotate(10deg)}
            """
        )
        val red = style.effects.textLooks.getValue("redtext")
        assertEquals(0xFFFF0000.toInt(), red.color)
        assertEquals(true, red.bold)
        assertEquals("rotate", style.effects.modifiers.getValue("/x").target.transform.single().name)
        assertEquals(0xFF00FF00.toInt(), style.nameFlairs.forName("Bob")!!.look!!.color)
        assertEquals(0xFF00FFFF.toInt(), style.nameFlairs.forName("Bob")!!.messageLook!!.color)
        assertEquals("scalex", style.effects.classFx.getValue("dogflip").target.transform.single().name)
    }

    @Test fun anImportantRuleInAnotherSheetToo() {
        val style = page(v4cScriptCss to "https://v4c.xyz/v4c/v4c-script/v4c-script-release.css",
            ".chat-msg-v4cbot .username {color: #ff0000}" to "https://cytu.be/r/v4c")
        assertEquals(0xFF6DFF8D.toInt(), style.nameFlairs.forName("v4cbot")!!.look!!.color)
    }

    @Test fun theOrderThePageHasThemIn() {
        val imports = mapOf("own-import.css" to listOf("nested.css"))
        val order = ChannelStyle.pageOrder(
            external = "external.css",
            ownImports = listOf("own-import.css", "shared.css"),
            scriptSheets = listOf("script.css", "shared.css"),
            importsOf = { imports[it].orEmpty() }
        )
        // A sheet imported and added by the script too counts where it's last.
        assertEquals(listOf("external.css", "nested.css", "own-import.css", null, "script.css", "shared.css"), order)
    }

    @Test fun howSpecificASelectorIs() {
        assertEquals(10102, selectorSpecificity("#a .b c::after"))
        assertEquals(200, selectorSpecificity(".a:hover"))
        assertEquals(101, selectorSpecificity("div:not(.x)"))
        assertEquals(1, selectorSpecificity(":where(.x) p"))
        assertEquals(101, selectorSpecificity("a[href=\"x.y\"]"))
        assertEquals(1, selectorSpecificity("::before"))
        assertEquals(1, selectorSpecificity(":before"))
        assertEquals(0, selectorSpecificity("*"))
        assertEquals(101, selectorSpecificity("li:nth-child(2)"))
        assertEquals(10201, selectorSpecificity("#messagebuffer>div.chat-msg-Bob .username"))
        assertEquals(10000, selectorSpecificity(":not(.a, #b)"))
        assertEquals(10001, selectorSpecificity("li:not(:is(.a, .b), #c)"))
    }

    @Test fun aSelectorListSplitsOnlyAtItsOwnCommas() {
        assertEquals(listOf(".a:is(.b, .c) p", " [title=\"x,y\"]", " .d"),
            selectorList(".a:is(.b, .c) p, [title=\"x,y\"], .d"))
        val css = ".x:not(.a, .b), .redtext {color: #00ff00} #messagebuffer :is(.y, .z), .greentext {color: #ff0000}"
        val looks = ChannelStyle.parse(css).effects.textLooks
        assertEquals(0xFF00FF00.toInt(), looks.getValue("redtext").color)
        assertEquals(0xFFFF0000.toInt(), looks.getValue("greentext").color)
    }

    @Test fun theMoreSpecificRuleWinsWhateverTheOrder() {
        val css = """
            #messagebuffer .redtext {color: #ff0000} .redtext {color: #0000ff}
            .bluetext {color: #ff0000} #messagebuffer .bluetext {color: #0000ff}
            .pinktext {color: #0000ff !important} #messagebuffer .pinktext {color: #ff0000}
            #messagebuffer .chat-msg-Bob .username {color: #00ff00} .chat-msg-Bob .username {color: #ff0000}
            span.userlist_op {color: #ff0000 !important} .userlist_op {color: #0000ff !important}
            #messagebuffer .chat-msg-Ann .username::after {content: "A"} .chat-msg-Ann .username::after {content: "B"}
        """
        val style = ChannelStyle.parse(css)
        val looks = style.effects.textLooks
        assertEquals(0xFFFF0000.toInt(), looks.getValue("redtext").color)
        assertEquals(0xFF0000FF.toInt(), looks.getValue("bluetext").color)
        // !important still beats a more specific selector.
        assertEquals(0xFF0000FF.toInt(), looks.getValue("pinktext").color)
        assertEquals(0xFF00FF00.toInt(), style.nameFlairs.forName("Bob")!!.look!!.color)
        assertEquals(0xFFFF0000.toInt(), style.nameColors.websiteColor(2.0))
        assertEquals(listOf(FlairPart.Text("A")), style.nameFlairs.forName("Ann")!!.after)
    }

    @Test fun aSemicolonInQuotesOrBracketsDoesntEndTheDeclaration() {
        val css = """
            .chat-msg-Bob .username::after {content: ";)"; color: #ff0000}
            .chat-msg-Ann .username::before {content: url("https://x.test/cake;v=2.png")}
        """
        val flairs = ChannelStyle.parse(css).nameFlairs
        assertEquals(listOf(FlairPart.Text(";)", 0xFFFF0000.toInt())), flairs.forName("Bob")!!.after)
        assertEquals(listOf<FlairPart>(FlairPart.Picture("https://x.test/cake;v=2.png")), flairs.forName("Ann")!!.before)
    }

    @Test fun aFlairSplitOverRulesIsOneFlair() {
        val css = """
            .chat-msg-Bob .username::before {content: ""; width: 16px; height: 16px}
            #messagebuffer .chat-msg-Bob .username::before {background-image: url(https://x.test/cake.png)}
        """
        assertEquals(
            listOf<FlairPart>(FlairPart.Picture("https://x.test/cake.png", 1f)),
            ChannelStyle.parse(css).nameFlairs.forName("Bob")!!.before
        )
    }

    @Test fun aPersonsOwnRuleKeepsWhatEveryoneLikeThemHas() {
        val css = """
            div[class^="chat-msg-Bot"] .username::after {content: "🤖"}
            .chat-msg-BotJoe .username {color: #00ff00}
            #messagebuffer .chat-msg-BotAnn .username::after {content: none}
        """
        val flairs = ChannelStyle.parse(css).nameFlairs
        val joe = flairs.forName("BotJoe")!!
        assertEquals(listOf<FlairPart>(FlairPart.Text("🤖")), joe.after)
        assertEquals(0xFF00FF00.toInt(), joe.look!!.color)
        // Undone for her by her own, stronger rule; still there for the rest.
        assertEquals(emptyList<FlairPart>(), flairs.forName("BotAnn")!!.after)
        assertEquals(listOf<FlairPart>(FlairPart.Text("🤖")), flairs.forName("BotSam")!!.after)
    }

    @Test fun aNameHiddenThenShownAgainIsShown() {
        val shown = """
            .chat-msg-Bob::before {content: "Other: "}
            .chat-msg-Bob .username {display: none}
            #messagebuffer .chat-msg-Bob .username {display: inline}
        """
        assertNull(ChannelStyle.parse(shown).nameFlairs.forName("Bob")!!.replacement)
        val hidden = shown.replace("#messagebuffer .chat-msg-Bob .username {display: inline}", "")
        assertEquals("Other", ChannelStyle.parse(hidden).nameFlairs.forName("Bob")!!.replacement)
    }

    @Test fun aHideALaterOrStrongerRuleUndoesIsUndone() {
        val css = """
            .server-msg-disconnect {display: none}
            #messagebuffer .server-msg-disconnect {display: block}
            .server-whisper {display: none !important}
            #messagebuffer .server-whisper {display: block}
            #messagebuffer .chat-msg-spam {display: none}
            .chat-msg-spam {display: block}
            img[src="https://x.test/a.png"] {display: none}
            img[src="https://x.test/b.png"] {display: none}
            img[src="https://x.test/b.png"] {display: inline}
        """
        val style = ChannelStyle.parse(css)
        assertEquals(setOf("server-whisper"), style.hiddenMessages.classes)
        assertEquals(setOf("spam"), style.hiddenMessages.names)
        assertEquals(setOf("https://x.test/a.png"), style.effects.hiddenImages)
    }

    @Test fun snowFixedInOneRuleAndMovingInAnotherStillFalls() {
        val css = """
            @keyframes fall {from {top: -10%} to {top: 100%}}
            .snowflake {position: fixed; color: #ffffff}
            .snowflake {animation: fall 12s linear infinite}
            .note {animation: fall 12s linear infinite}
        """
        val style = ChannelStyle.parse(css)
        assertEquals(setOf("snowflake"), style.effects.floating)
        assertEquals(12_000L, style.floaters.getValue("snowflake").fallMs)
        assertEquals(0xFFFFFFFF.toInt(), style.floaters.getValue("snowflake").color)
    }

    @Test fun theMoreSpecificEmoteSizeWins() {
        assertEquals(60f, ChannelStyle.parse("img.channel-emote {max-height: 60px} .channel-emote {max-height: 30px}").effects.baseEmotePx)
        assertEquals(30f, ChannelStyle.parse("img.channel-emote {max-height: 60px} .channel-emote {max-height: 30px !important}").effects.baseEmotePx)
    }

    @Test fun theChannelsOwnCssIsKeptWhenItsLinkedSheetsAreHuge() {
        // Six linked sheets as big as one may be: over the page's budget.
        val filler = ".f{content:\"" + "x".repeat(9_000) + "\"}\n"
        val linked = (1..6).map { n -> filler.repeat(25) to "https://x.test/$n.css" }
        val own = ".userlist_owner{color:#00ff00 !important}" to null
        val style = ChannelStyle.parsePage(linked + own, "https://cytu.be/r/test")
        assertEquals(0xFF00FF00.toInt(), style.nameColors.owner)
    }
}
