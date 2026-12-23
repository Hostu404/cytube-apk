package com.cytube.mobile.ui.channel

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.cytube.mobile.net.ChatMessage
import com.cytube.mobile.net.EmoteEffects
import com.cytube.mobile.net.TextLook

// How the website shows a message sent with one of CyTube's chat commands:
// from its formatChatMessage (util.js), its stylesheet (cytube.css) and its
// usual theme (slate.css). A whole message as a spoiler (/sp) is ChatHtml's.

/** How the website's own stylesheet draws a [kind] of message, under
 *  whatever the channel's says: a /me, and a /shout (/say and /rcv are the
 *  same). Null for the rest, drawn as chat is. */
internal fun siteLookOf(kind: String, overVideo: Boolean): TextLook? = when (kind) {
    "action" -> if (overVideo) ACTION_OVER_VIDEO else ACTION
    "shout" -> SHOUT
    else -> null
}

private val ACTION = TextLook(color = 0xFF888888.toInt(), italic = true)

/** Chat is white over the video, not light grey: so this is lighter too. */
private val ACTION_OVER_VIDEO = ACTION.copy(color = 0xFFB0B0B0.toInt())

/** 18pt, which is 24px; the rest of the website's chat is 14. */
private val SHOUT = TextLook(color = 0xFFFF0000.toInt(), bold = true, scale = 24f / 14f)

/** What starts a /me: its sender's name, as part of the sentence ("Dan
 *  waves") and in its style. Marked ([CHAT_NAME_TAG]) as any name is, so a
 *  tap on it is a tap on the name. */
internal fun actionName(msg: ChatMessage, effects: EmoteEffects): AnnotatedString = buildAnnotatedString {
    // A "/me >grins" is green all through; a /me's own look is on the whole
    // text already.
    withStyle(if (msg.addClass == "greentext") ChatHtml.greentextStyle(effects) else SpanStyle()) {
        pushStringAnnotation(CHAT_NAME_TAG, msg.username)
        append(msg.username)
        pop()
        append(" ")
    }
}

/** How the name in front of [msg] is drawn: in [color], but a site
 *  administrator's (/a) on a label, and a shout's as the rest of it is, in
 *  [look], unless it's a moderator's with their hat on: their rank's colour
 *  shows there too. */
internal fun nameStyleOf(msg: ChatMessage, color: Color, look: TextLook?): SpanStyle = when {
    msg.adminLabel != null ->
        SpanStyle(color = Color.White, background = LABEL_COLORS[msg.adminLabel] ?: DEFAULT_LABEL, fontWeight = FontWeight.Bold)
    look == null || !msg.nameAsKind -> SpanStyle(color = color)
    msg.modFlair == null -> SpanStyle(fontWeight = FontWeight.Bold)
    else -> colorIn(look, color).copy(fontWeight = FontWeight.Bold)
}

/** [color], for a part of a text that's all drawn in [look]: with a gradient
 *  over it, only another brush shows. */
internal fun colorIn(look: TextLook?, color: Color): SpanStyle =
    if (look?.gradient == null) SpanStyle(color = color) else SpanStyle(brush = Brush.linearGradient(listOf(color, color)))

/** The labels /a can ask for, by their class on the page. */
private val LABEL_COLORS = mapOf(
    "label-primary" to Color(0xFF7A8288),
    "label-success" to Color(0xFF62C462),
    "label-info" to Color(0xFF5BC0DE),
    "label-warning" to Color(0xFFF89406),
    "label-danger" to Color(0xFFEE5F5B)
)
private val DEFAULT_LABEL = Color(0xFF3A3F44)
