package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Color
import com.cytube.mobile.net.Poll
import com.cytube.mobile.net.imageTagUrls
import com.cytube.mobile.net.removeImageTags
import com.cytube.mobile.net.unwrapImageTags
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** `[img](address)` pictures in poll titles (v4c's), addresses with
 *  parentheses of their own included. */
class PollPicturesTest {

    private val picture = "https://v4cup.b-cdn.net/store/movies/_v4c_edits/Untitled%20(4).png"

    /** A poll titled "[img](picture)", as the server sends it: escaped, with
     *  the address made a link (the form v4c's own script looks for). */
    private val fromTheServer = Poll.from(
        JSONObject().put("initiator", "eve").put("options", listOf("yes")).put("counts", listOf(0)).put(
            "title",
            "[img]&#40;<a href=\"https://v4cup.b-cdn.net/store/movies/_v4c_edits/Untitled%20&#40;4&#41;.png&#41;\" " +
                "target=\"_blank\" rel=\"noopener noreferer\">" +
                "https://v4cup.b-cdn.net/store/movies/_v4c_edits/Untitled%20&#40;4&#41;.png&#41;</a>"
        )
    )

    @Test fun aPictureWhoseAddressHasParenthesesLoadsWhole() {
        assertEquals("[img]($picture)", fromTheServer.title)
        assertEquals(listOf(picture), imageTagUrls(fromTheServer.title))
        // Nothing of the address left over as text.
        assertEquals("", removeImageTags(fromTheServer.title))
    }

    @Test fun theChatNoticeLinksTheWholeAddress() {
        // As ChannelViewModel announces it.
        val notice = ChatHtml.render(
            raw = "eve opened a poll: \"${unwrapImageTags(fromTheServer.title)}\"",
            greentext = false,
            linkColor = Color.Unspecified,
            showImages = true
        ).text
        assertEquals("eve opened a poll: \"$picture\"", notice.text)
        assertEquals(picture, notice.getStringAnnotations(ChatHtml.LINK_TAG, 0, notice.length).single().item)
    }

    @Test fun parenthesesInPairsArePartOfTheAddress() {
        val title = "[img](https://w.example/Foo_(bar).png)[IMG](https://i.example/a(1)(2).gif) (vote!)"
        assertEquals(listOf("https://w.example/Foo_(bar).png", "https://i.example/a(1)(2).gif"), imageTagUrls(title))
        assertEquals("(vote!)", removeImageTags(title))
        assertEquals("https://w.example/Foo_(bar).pnghttps://i.example/a(1)(2).gif (vote!)", unwrapImageTags(title))
        // The tag ends at its own ")": what follows it isn't the address.
        assertEquals(listOf("https://i.example/a.png"), imageTagUrls("[img](https://i.example/a.png)(b)"))
        assertEquals(listOf("https://i.example/a.png"), imageTagUrls("[img](https://i.example/a.png))"))
    }

    @Test fun oneNotInAPairIsReadAsBefore() {
        // Up to the first ")".
        assertEquals(listOf("https://i.example/a(b.png"), imageTagUrls("[img](https://i.example/a(b.png)"))
        assertEquals(listOf("https://i.example/a"), imageTagUrls("[img](https://i.example/a)b.png)"))
        assertEquals("https://i.example/ab.png)", unwrapImageTags("[img](https://i.example/a)b.png)"))
    }

    @Test fun aSpaceStillEndsIt() {
        assertEquals(emptyList<String>(), imageTagUrls("[img](https://i.example/a (1).png)"))
        assertEquals(emptyList<String>(), imageTagUrls("[img](https://i.example/a(1 ).png)"))
    }
}
