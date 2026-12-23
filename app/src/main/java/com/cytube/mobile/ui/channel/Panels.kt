package com.cytube.mobile.ui.channel

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncDisabled
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.layout.BoxWithConstraints
import com.cytube.mobile.net.TextLook
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.net.toUri
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.Image
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.cytube.mobile.data.isIgnoredName
import com.cytube.mobile.net.ModPowers
import com.cytube.mobile.net.NewPoll
import com.cytube.mobile.net.PersonAction
import com.cytube.mobile.net.PlaylistAction
import com.cytube.mobile.net.ChannelUser
import com.cytube.mobile.net.Emote
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.ChatMessage
import com.cytube.mobile.net.MediaTypes
import com.cytube.mobile.net.NameColors
import com.cytube.mobile.net.NameFlair
import com.cytube.mobile.net.NameFlairs
import com.cytube.mobile.net.Snowfall
import com.cytube.mobile.net.PlaylistItem
import com.cytube.mobile.net.Poll
import com.cytube.mobile.net.imageTagUrls
import com.cytube.mobile.net.removeImageTags
import com.cytube.mobile.net.resolveMediaUrl
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.cytube.mobile.ui.isTvDevice
import kotlin.time.Duration.Companion.milliseconds

/** One shared, immutable formatter rather than a new SimpleDateFormat for
 *  every chat row every time it's composed. */
private val CHAT_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun formatTime(timestamp: Long): String =
    CHAT_TIME_FORMAT.format(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()))

/**
 * Emote box height, in sp so it tracks the user's font scale. CyTube emotes are
 * typically 28-32px tall; 20sp rendered them noticeably smaller than the site.
 * Placeholders taller than the line box would inflate every chat row, so this is
 * the practical ceiling before rows start growing — used for an emote sitting
 * inline in a sentence, where a taller placeholder inflates that whole row.
 */
private const val EMOTE_HEIGHT = EmoteImages.INLINE_HEIGHT_SP

/**
 * A message that's nothing but emotes (see ChatHtml.Rendered.soloEmoteCount)
 * has no sentence around it for a taller row to crowd, so it can afford to
 * actually be seen — roughly double EMOTE_HEIGHT, the same move Discord/
 * Telegram/Slack make for an emoji-only message.
 */
private const val SOLO_EMOTE_HEIGHT = EmoteImages.SOLO_HEIGHT_SP

/** Only the newest this many chat messages animate their text (see
 *  animatedChatText); older ones keep their first colour. */
private const val ANIMATED_TEXT_NEWEST = 6

/** How far an emote's width-to-height ratio has to be off before its row is
 *  laid out again for it. */
internal const val ASPECT_CHANGE = 0.05f

/**
 * Inline content needs a size before the image has loaded, but emotes are all
 * sorts of shapes. So each emote's real aspect ratio is recorded the first time
 * it loads, usually by the prefetch as its message arrives (EmoteImages), so
 * the row is drawn the right width from the start; one that isn't known yet
 * gets a square until it loads.
 */
internal object EmoteAspect {
    // A plain map, not Compose state: a mutableStateMapOf read by every row
    // would invalidate every visible chat row on each newly loaded emote
    // (state maps notify all readers on any write). Rows watch their own
    // emotes instead — see inlineEmotes. Only touched on the main thread
    // (composition and Coil's callbacks, which run there).
    private val ratios = HashMap<String, Float>()
    // A long session across a few busy channels can see thousands of
    // distinct emote URLs, so the map is capped with a blunt full-clear once
    // it has clearly grown past any single channel's real emote set. Losing
    // cached ratios just means a brief re-measure flicker next time those
    // emotes render.
    private const val MAX_ENTRIES = 500

    /** Pictures smaller than chat asks for, by their own height in pixels
     *  (see emoteBoxHeight). */
    private val naturalHeights = HashMap<String, Int>()

    operator fun get(url: String): Float? = ratios[url]

    /** [url]'s own height in pixels, if it's smaller than chat draws emotes. */
    fun naturalHeightPx(url: String): Int? = naturalHeights[url]

    /** Remembers [url]'s shape: a new emote, or a real change in one; and
     *  its own height when that's smaller than asked for ([naturalHeightPx]:
     *  a picture is never enlarged, so that's its real size). */
    fun record(url: String, ratio: Float, naturalHeightPx: Int? = null) {
        if (naturalHeightPx != null && naturalHeightPx > 0) {
            if (naturalHeights.size >= MAX_ENTRIES && url !in naturalHeights) naturalHeights.clear()
            naturalHeights[url] = naturalHeightPx
        }
        val previous = ratios[url]
        if (previous != null && abs(previous - ratio) < ASPECT_CHANGE) return
        if (ratios.size >= MAX_ENTRIES && previous == null) ratios.clear()
        ratios[url] = ratio
    }
}

/**
 * How tall, in sp, chat draws an emote it draws [emoteHeightSp] tall: that,
 * or the picture's own size if it's smaller ([naturalHeightPx], one image
 * pixel to a dp, as the website draws one pixel to a CSS pixel). The website
 * never enlarges a picture, so a channel's see-through 1x1 marker emote
 * (sneedtv's "/shaking", written before the emote it shakes) is invisible
 * there; enlarged to emote size it left a wide blank gap in the line.
 */
internal fun emoteBoxHeight(emoteHeightSp: Float, naturalHeightPx: Int?, density: Density): Float {
    if (naturalHeightPx == null) return emoteHeightSp
    val natural = with(density) { naturalHeightPx.dp.toSp().value }
    return natural.coerceIn(0.5f, emoteHeightSp)
}

/**
 * These inline emotes drawn see-through, at [alpha] (Settings' "Nico emote
 * opacity", for the Niconico overlay only): the same placeholders, so
 * nothing moves, with each emote's drawing faded. Unchanged when solid.
 */
internal fun Map<String, InlineTextContent>.withAlpha(alpha: Float): Map<String, InlineTextContent> {
    val a = if (alpha.isNaN()) 1f else alpha.coerceIn(0f, 1f)
    if (a >= 1f || isEmpty()) return this
    return mapValues { (_, content) ->
        InlineTextContent(content.placeholder) { id ->
            Box(Modifier.fillMaxSize().alpha(a)) { content.children(id) }
        }
    }
}

/** [content] with the width it's given (px), measured only when [needed]: a
 *  chat row with text that moves (see inlineMotions). Null otherwise. */
@Composable
private fun WithRowWidth(needed: Boolean, content: @Composable (Int?) -> Unit) {
    if (!needed) content(null)
    else BoxWithConstraints { content(if (constraints.hasBoundedWidth) constraints.maxWidth else null) }
}

/** Where AnnotatedString.appendInlineContent keeps an inline content id
 *  (foundation's own INLINE_CONTENT_TAG, which isn't public). */
internal const val INLINE_CONTENT_TAG = "androidx.compose.foundation.text.inlineContent"

/** CyTube's chat text, in CSS px: what a channel's px values in moving
 *  text are measured against. */
private const val CHAT_TEXT_CSS_PX = 14f

/**
 * The boxes of text the channel's CSS moves (see ChatHtml.MotionBox), as
 * inline content: each as big as its text laid out the row's way ([style],
 * with [inline]'s emotes), no wider than the row ([maxWidthPx]), as an
 * inline-block is on the page, and drawn moving by MovingText.
 */
@Composable
private fun inlineMotions(
    boxes: Map<String, ChatHtml.MotionBox>,
    style: TextStyle,
    inline: Map<String, InlineTextContent>,
    textFx: List<TextLook>,
    maxWidthPx: Int,
    animateColors: Boolean,
    overVideo: Boolean
): Map<String, InlineTextContent> {
    if (boxes.isEmpty()) return emptyMap()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Not [style]'s size: a px doesn't grow with the text (a bigger /shout).
    val chatTextSize = MaterialTheme.typography.bodyMedium.fontSize
    return remember(boxes, style, inline, textFx, maxWidthPx, density, chatTextSize, animateColors, overVideo) {
        val width = maxWidthPx.coerceAtLeast(1)
        val pxScale = with(density) { chatTextSize.toPx() } / CHAT_TEXT_CSS_PX
        boxes.mapValues { (_, box) ->
            val placeholders = box.text.getStringAnnotations(INLINE_CONTENT_TAG, 0, box.text.length)
                .mapNotNull { a -> inline[a.item]?.let { AnnotatedString.Range(it.placeholder, a.start, a.end) } }
            // As ChatText draws it.
            val shown = StyledText(box.text, style).asOnPage()
            val size = measurer.measure(
                shown.text, shown.style, placeholders = placeholders, constraints = Constraints(maxWidth = width)
            ).size
            InlineTextContent(
                Placeholder(
                    width = with(density) { size.width.coerceAtLeast(1).toSp() },
                    height = with(density) { size.height.coerceAtLeast(1).toSp() },
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                )
            ) {
                MovingText(box, style, inline, textFx, width, pxScale, animateColors, overVideo)
            }
        }
    }
}

@Composable
private fun inlineEmotes(
    urls: List<String>,
    emoteHeight: Float = EMOTE_HEIGHT,
    /** Emotes drawn with a channel modifier, by id (see ChatHtml.EmoteFx). */
    fx: Map<String, ChatHtml.EmoteFx> = emptyMap()
): Map<String, InlineTextContent> {
    if (urls.isEmpty()) return emptyMap()
    val density = LocalDensity.current
    // Bumped when one of THIS row's own emotes loads a different shape from
    // the one its space was made with, so only this row re-lays-out with the
    // right width (see EmoteAspect). Compared with what the row used, not
    // with whether the shape was news: another row with the same emote may
    // have recorded it first.
    var aspectVersion by remember(urls) { mutableIntStateOf(0) }
    return remember(urls, emoteHeight, density, aspectVersion, fx) {
        val heightPx = with(density) { emoteHeight.sp.roundToPx() }.coerceAtLeast(1)
        urls.distinct().associateWith { url ->
            val effect = fx[url]
            if (effect != null) {
                // As wide as the widest emote in it (two, stacked, for an
                // "/overlay"); smaller for one sized down ("/tiny"), though
                // never below half size: the channel's own sizes are made
                // for emotes several times bigger than chat's.
                fun fxRatio() = effect.urls.maxOf { (EmoteAspect[it] ?: 1f).coerceIn(0.2f, 6f) }
                val ratio = fxRatio()
                val size = emoteHeight * (effect.modifier.target.sizeFactor?.coerceIn(0.5f, 1f) ?: 1f)
                return@associateWith InlineTextContent(
                    Placeholder(
                        width = (size * ratio).sp,
                        height = size.sp,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                    )
                ) {
                    FxEmote(effect, heightPx) { emoteUrl, emoteRatio ->
                        EmoteAspect.record(emoteUrl, emoteRatio)
                        if (abs(fxRatio() - ratio) >= ASPECT_CHANGE) aspectVersion++
                    }
                }
            }
            fun plainRatio() = (EmoteAspect[url] ?: 1f).coerceIn(0.2f, 6f)
            fun plainHeight() = emoteBoxHeight(emoteHeight, EmoteAspect.naturalHeightPx(url), density)
            val ratio = plainRatio()
            val height = plainHeight()
            InlineTextContent(
                Placeholder(
                    width = (height * ratio).sp,
                    height = height.sp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                )
            ) {
                // One copy of the picture for every row and Niconico comment
                // showing it (see SharedEmotes).
                Image(
                    painter = rememberSharedEmotePainter(url, heightPx) { shape, naturalHeightPx ->
                        EmoteAspect.record(url, shape, naturalHeightPx)
                        if (abs(plainRatio() - ratio) >= ASPECT_CHANGE || abs(plainHeight() - height) >= 0.5f) aspectVersion++
                    },
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatPanel(
    messages: ImmutableList<ChatMessage>,
    /** Why the box can't send just now, which it says, greyed out; null when
     *  it can (see ChannelUiState.chatHold). */
    hold: String?,
    showEmotes: Boolean,
    emotes: EmoteSet,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** TV: the remote stops at the box though it can't send ([hold]), as the
     *  buttons beside it are reached from there. It takes no typing then. */
    stopAtBox: Boolean = false,
    // TV only (see TvChatView) — the message list has no business capturing
    // D-pad focus at all there: the whole point of that screen is a fixed
    // video -> Nico -> chat bar stop order, and a chat message list that can
    // steal focus (and, via Compose's default focus-into-view behavior,
    // scroll itself away from the latest message) breaks both halves of
    // that at once. False everywhere else, since phone/touch chat obviously
    // still needs to scroll by hand.
    messagesFocusable: Boolean = true,
    // TV only — lets TvChatView attach its own FocusRequester/key handling
    // (jump here from Nico on Down, jump back to Nico on Up) to the actual
    // input field, without ChatPanel needing to know anything about Nico or
    // focus requesters itself.
    inputFieldModifier: Modifier = Modifier,
    // TV only — there's no touch to pick an emote with, and the emote
    // picker's own grid is a whole separate focus surface this screen's
    // fixed video -> Nico -> chat bar stop order was never built to host.
    showEmotePickerButton: Boolean = true,
    /** Over video: something at the start of the message box, where the
     *  emotes' button would be (TV's hybrid chat: its vote and CC buttons). */
    boxLeading: (@Composable () -> Unit)? = null,
    /** The local user's name: other people's messages mentioning it get
     *  highlighted (see buildMentionRegex). Null for no highlighting. */
    highlightName: String? = null,
    /** Private-message support (phone only): null turns it off entirely,
     *  which is what TV passes — PMs still show there, just with no way to
     *  start or reply to one. Given a name, switches the input to a PM to
     *  that person (ChannelViewModel.startPm). */
    onStartPm: ((String) -> Unit)? = null,
    /** Who the input is currently sending private messages to, if anyone. */
    pmTarget: String? = null,
    onCancelPm: () -> Unit = {},
    /** Staff names' colours (see chatNameColor). */
    nameColors: NameColors = NameColors.NONE,
    /** A colour filter the channel's CSS puts over its chat, as a 4x5
     *  colour matrix (see ChatFilters); null for none. */
    chatFilter: List<Float>? = null,
    /** What the channel's CSS adds to people's names (see NameFlair). */
    nameFlairs: NameFlairs = NameFlairs.NONE,
    /** Snow the channel makes fall over its page, drawn lightly behind the
     *  messages (see SnowLayer); null for none. Never over video. */
    snowfall: Snowfall? = null,
    /** Drink calls since this video started (see DrinkBar); 0 hides it. */
    drinkCount: Int = 0,
    /** Someone's messages in a row under their name once (Settings on a
     *  phone; always on TV); off, each has its own name and time. */
    groupMessages: Boolean = false,
    /** What you've sent here, for the box's ↑ and ↓ (phone only; see
     *  SentChat). */
    sentChat: SentChat = SentChat.EMPTY,
    /** The emotes you've used here lately, newest first, for the top of the
     *  emote sheet (phone only; see RecentEmotes). */
    recentEmotes: ImmutableList<String> = persistentListOf(),
    /** The server just dropped a message for coming too fast
     *  (ChannelUiState.chatCoolingDown): for that moment the box keeps what's
     *  typed rather than sending it to be dropped too. */
    coolingDown: Boolean = false,
    /** Drawn over video (hybrid chat, in fullscreen), laid out over the whole
     *  screen it's given:
     *  - the messages down one side ([overVideoOnRight]), from the bottom
     *    up, compact (no time by the name), outlined, each with a slim bar
     *    in its sender's colour down its outer edge;
     *  - links in them plain text, a tap on one doing nothing, so a mis-tap
     *    can't throw you out into a browser;
     *  - the message box in the middle of the bottom edge, one light pill,
     *    clear of the messages, there with the fullscreen controls
     *    ([showBox]) and while it's in use, sending putting it away with the
     *    keyboard;
     *  - with [fadeOldMessages], each message fading back 15 seconds after
     *    it came in, scrolling the chat bringing them all back, or on TV the
     *    message box being up (see fades, below);
     *  - the messages [overVideoTextScale] times their usual size;
     *  - a physical keyboard's typing going into the box when nothing's
     *    being typed in, and the box put away, keyboard and all, when it's
     *    in use but empty and untouched for a while;
     *  - nothing fading at the top of the list, there being no one colour
     *    behind it to fade into. */
    overVideo: Boolean = false,
    /** Over video: a tap beside the messages (not on one), which is a tap on
     *  the video. The keyboard's put away first. */
    onTapOutside: () -> Unit = {},
    /** Over video: the fullscreen controls are up, and the message box with
     *  them (one tap on the video shows it all; see HybridChatLayer). */
    showBox: Boolean = false,
    /** Over video: how solid the messages are (Settings.hybridChatOpacity),
     *  resting or not. */
    overVideoOpacity: Float = 1f,
    /** Over video: the messages down the right side of the screen, rather
     *  than the left (the default; Settings.hybridChatRight). */
    overVideoOnRight: Boolean = false,
    /** Over video: Fade old messages (Settings.hybridChatDims). */
    fadeOldMessages: Boolean = false,
    /** Over video: how big the messages are, emotes and all
     *  (Settings.hybridChatTextSize); 1 is their usual size. */
    overVideoTextScale: Float = 1f,
    /** Coming up with a PM already started ([pmTarget] set) puts the cursor
     *  in the box, keyboard up, as starting one here does. False leaves the
     *  keyboard down that once (hybrid chat coming up over the video). */
    focusPmOnOpen: Boolean = true,
    /** What's in the message box, from whoever shows the chat in more than
     *  one place (see ChatBoxState). */
    box: ChatBoxState = remember { ChatBoxState() }
) {
    val canSend = hold == null
    val context = LocalContext.current
    val mentionRegex = remember(highlightName) { highlightName?.let(::buildMentionRegex) }
    val inputFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val isTv = remember { isTvDevice(context) }
    val listBackground = MaterialTheme.colorScheme.background
    var inputFocused by remember { mutableStateOf(false) }
    // Phone: Back from the message box only leaves the box. The keyboard
    // takes the first Back itself; without this, the next one (box still
    // focused, keyboard gone) left the channel, or put the app away. TV has
    // its own Back handling for the chat view (ChannelScreen).
    BackHandler(enabled = inputFocused && !isTv) {
        keyboard?.hide()
        focusManager.clearFocus()
    }
    // Leaving the app with the box focused brought it back focused, with the
    // keyboard up. Come back to the chat instead; the draft is kept.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (!isTv) focusManager.clearFocus()
    }
    // Starting a PM (from a message or the user list) puts the cursor
    // straight in the box, keyboard up, ready to type.
    var pmFocusArmed by remember { mutableStateOf(focusPmOnOpen) }
    LaunchedEffect(pmTarget) {
        if (pmTarget != null && onStartPm != null && pmFocusArmed) runCatching { inputFocus.requestFocus() }
        pmFocusArmed = true
    }
    var draft by box::draft
    var showEmotePicker by remember { mutableStateOf(false) }
    // The box's ↑ and ↓ (phone only), as Up and Down in the website's chat
    // line: back and forth through what you've sent to whoever the box is
    // sending to (see SentChat). Only while the box is empty, or has one of
    // them in it just as it was sent: changed in any way (typed in, or a
    // reply or an emote put in), it's a draft, and they're out of the way.
    // [recalling] is which one's in it.
    val conversation = conversationOf(pmTarget)
    val sent = remember(sentChat, conversation, isTv) { if (isTv) emptyList() else sentChat.of(pmTarget) }
    var recalled by box::recalled
    val recalling = recalled
        ?.takeIf { it.conversation == conversation && it.text == draft.text && sent.getOrNull(it.index) == it.text }
        ?.index
    val canRecall = canSend && sent.isNotEmpty() && (draft.text.isEmpty() || recalling != null)
    fun recall(i: Int) {
        if (i in sent.indices) {
            recalled = Recalled(conversation, i, sent[i])
            draft = TextFieldValue(sent[i], TextRange(sent[i].length))
        } else {                                            // down past the newest: an empty box again
            recalled = null
            draft = TextFieldValue("")
        }
    }
    fun recallOlder() {
        val i = (recalling ?: sent.size) - 1
        if (i >= 0) recall(i)
    }
    fun recallNewer() {
        recalling?.let { recall(it + 1) }
    }
    // One brought back belongs to its conversation: switching to another
    // (out of a PM into public chat, say) with it still in the box as it
    // was takes it out, so it can't go there by mistake. A draft stays.
    LaunchedEffect(conversation) {
        val r = recalled ?: return@LaunchedEffect
        if (r.conversation == conversation) return@LaunchedEffect
        if (draft.text == r.text) draft = TextFieldValue("")
        recalled = null
    }
    // Over video the message box keeps out of the way: it's there with the
    // fullscreen controls (a tap on the video, or chat coming up), and while
    // it's in use (typed in, something in it, the emote sheet up). One short
    // fade each way, on the box's own layer: nothing else redraws for it.
    val boxShown = !overVideo || showBox || inputFocused || draft.text.isNotEmpty() || showEmotePicker
    val boxAlpha = animateFloatAsState(
        targetValue = if (boxShown) 1f else 0f,
        animationSpec = tween(if (boxShown) HYBRID_FADE_IN_MS else HYBRID_FADE_OUT_MS),
        label = "messageBox"
    )
    val listState = rememberLazyListState()

    // How fast messages are arriving, for the jump button below.
    val arrivals = remember { ChatArrivals() }
    var arrivalsPerSecond by remember { mutableFloatStateOf(0f) }

    // Only follow new messages when the user is already at the bottom. Yanking
    // the list down while someone is reading back is the single most annoying
    // thing a chat client can do. Not recomputed from the layout on every
    // message any more: chat now lands in batches (ChannelViewModel.
    // runChatPump), and right after a batch is laid out the last visible row
    // is several short of the end even for someone sitting at the bottom.
    //  - Reaching the very end (by any means) always means follow.
    //  - A scroll that ends having moved UP, or well short of the end, stops.
    //  - One that ends near the end without moving up (a touch at the bottom
    //    while a flood keeps landing) keeps following, and catches up on
    //    what arrived while the finger was down.
    // Following also means staying at the newest one when there's less room
    // for it all of a sudden, not only when another arrives: the keyboard
    // came up, or a message got bigger (the channel's styles are in, after
    // its recent chat).
    var following by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollForward }.collect { canScroll ->
            if (!canScroll) {
                following = true
            } else if (following && !listState.isScrollInProgress) {
                listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1)
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) return@collect
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull() ?: return@collect
            val itemsBelow = info.totalItemsCount - 1 - last.index
            // Fresh, not the rate from the last batch: after a flood ends
            // that would still say ~100/s and pull the user back down.
            arrivalsPerSecond = arrivals.perSecond(SystemClock.uptimeMillis())
            val slack = 3 + (arrivalsPerSecond * 0.5f).toInt()
            following = !listState.canScrollForward ||
                (!listState.lastScrolledBackward && itemsBelow <= slack)
            if (following && listState.canScrollForward && info.totalItemsCount > 0) {
                listState.scrollToItem(info.totalItemsCount - 1)
            }
        }
    }
    var countedUpToSeq by remember { mutableLongStateOf(Long.MIN_VALUE) }
    // Keeps the rate falling once a burst stops, while the button could be
    // showing — starting straight away, or the button flashed up on the
    // stale end-of-flood rate before the first update.
    LaunchedEffect(following) {
        while (!following) {
            arrivalsPerSecond = arrivals.perSecond(SystemClock.uptimeMillis())
            delay(500.milliseconds)
        }
    }

    // The very first time this channel's history actually has anything in
    // it, land on the newest message unconditionally — not gated on
    // following, since the LazyColumn's own layout can
    // still be settling from the empty-list state at the exact moment the
    // whole chat backlog arrives in one burst right after joining. There is
    // no way the user could have scrolled away from a chat that had nothing
    // in it yet, so this is always correct for a fresh join. Once that has
    // happened once, later messages go back to only following if the user
    // is already at the bottom, same as always. Each channel gets a fresh
    // ChatPanel (and view model), so this flag resets on the next channel
    // too.
    var hasJumpedToInitialBottom by remember { mutableStateOf(false) }

    // Keyed on the last message's own id, not messages.size: once the chat
    // buffer is full (MAX_CHAT_MESSAGES), appending trims the oldest message
    // at the same rate, so size never changes again and a key of messages.size
    // would silently stop autoscrolling for the rest of the session.
    LaunchedEffect(messages.lastOrNull()?.seq) {
        if (messages.isEmpty()) return@LaunchedEffect
        val now = SystemClock.uptimeMillis()
        if (countedUpToSeq != Long.MIN_VALUE) {
            arrivals.record(now, messages.count { it.seq > countedUpToSeq })
        }
        countedUpToSeq = messages.last().seq
        arrivalsPerSecond = arrivals.perSecond(now)
        if (!hasJumpedToInitialBottom) {
            hasJumpedToInitialBottom = true
            following = true
            listState.scrollToItem(messages.lastIndex)
        } else if (following && !listState.isScrollInProgress) {
            // Not mid-swipe: someone starting to scroll up must not be
            // yanked back down by the next batch before they let go.
            listState.scrollToItem(messages.lastIndex)
        }
    }

    // "Jump to latest", when getting back down by hand would take more than
    // a few seconds — see ChatJump. Touch only (TV has no scrolled-up chat).
    val showJump by remember(messagesFocusable) {
        derivedStateOf {
            if (!messagesFocusable || following) return@derivedStateOf false
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            ChatJump.shouldShow(
                itemsBelow = info.totalItemsCount - 1 - lastVisible.index,
                visibleItems = info.visibleItemsInfo.size,
                arrivalsPerSecond = arrivalsPerSecond
            )
        }
    }
    val scope = rememberCoroutineScope()

    // The app calls enableEdgeToEdge() (MainActivity), and nothing else in
    // the tree consumes the IME inset (no other imePadding()/
    // WindowInsets.ime use anywhere), so without this the keyboard just
    // draws over the message input field below.
    // The actual .imePadding() call is scoped to just the input row further
    // down, not this whole Column: it only needs to move that one Row, and
    // the LazyColumn's own `Modifier.weight(1f)` already gives up room to
    // whatever that row's total height ends up being, so scoping it there
    // is equivalent to applying it here — minus the risk of it interacting
    // with anything else this fillMaxSize() Column doesn't already handle.
    // (AndroidManifest.xml also now declares windowSoftInputMode="adjustResize"
    // — with edge-to-edge that triggers no actual window resize, but it stops
    // some OS versions from ALSO panning the window on top of this, which is
    // what was pushing the input field far higher than the keyboard needs.)
    // Over video, the side the messages are down: the end (the right, but
    // in a right-to-left language), or the start.
    val overVideoAtEnd = overVideoOnRight == (LocalLayoutDirection.current == LayoutDirection.Ltr)
    // Over video, with Fade old messages (Settings): each message fades back
    // once it's HYBRID_FADE_AFTER_MS old, by when it came in (so with chat
    // coming up, the older ones are faded already), and what's new stands
    // out. Scrolling the chat brings them all back up, to read, until
    // HYBRID_AWAKE_MS after it stops; nothing else does (a tap, the
    // controls, typing). On TV, where it isn't scrolled, the message box
    // does, for as long as it's up (the remote's ↓). The clock they're
    // judged by moves on only as the next one's time comes up: one wait, no
    // ticking. Without the setting, none of this runs.
    val fades = overVideo && fadeOldMessages
    val fadeClock = remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var scrolledAwake by remember { mutableStateOf(false) }
    if (fades) {
        LaunchedEffect(messages.lastOrNull()?.seq) {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                fadeClock.longValue = now
                val due = nextFadeDue(messages, now) ?: break
                delay((due - now).milliseconds)
            }
        }
        // Scrolling by hand: the list's own following of new messages jumps
        // there at once, never "in progress".
        LaunchedEffect(listState) {
            snapshotFlow { listState.isScrollInProgress }.collectLatest { scrolling ->
                if (scrolling) {
                    scrolledAwake = true
                } else if (scrolledAwake) {
                    delay(HYBRID_AWAKE_MS.milliseconds)
                    scrolledAwake = false
                }
            }
        }
    }
    val allBright = scrolledAwake || (isTv && boxShown)
    // The messages, and the jump down to the latest: under the box as usual,
    // or, over video, down their side by themselves.
    val messageList: @Composable (Modifier) -> Unit = { listModifier ->
        Box(listModifier) {
        // The snow, under the messages; but over the list's top fade (the
        // page's colour laid over its top edge, while there's more above),
        // which would hide it there.
        val snow = if (snowfall != null && !overVideo) rememberSnow(snowfall) else null
        val fading = snow != null && listState.canScrollBackward
        if (snow != null) SnowLayer(snow, Modifier.matchParentSize(), from = if (fading) CHAT_TOP_FADE else 0.dp)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
                // Messages scrolled up past the top edge fade out rather than
                // ending in a hard cut, which left a sliver of one showing:
                // the list's own background colour laid over its top edge,
                // fading to nothing. The chat sits on that colour (the
                // channel page's, or the TV chat's Surface), so this looks
                // just like fading the messages themselves out — which
                // needed the whole list drawn into a layer of its own, again
                // for every frame in which anything in it changed (each
                // batch of chat, every frame of every animated emote). Only
                // while there's something above to scroll back to.
                .drawWithContent {
                    // On TV, over video, where there's no scrolling up to
                    // it, a message the top edge cuts isn't drawn at all.
                    val cut = if (!overVideo || !isTv) 0 else {
                        listState.layoutInfo.cutAtTop { hybridGapAbove(messages, it, groupMessages).roundToPx() }
                    }
                    if (cut > 0) {
                        clipRect(left = -size.width, top = cut.toFloat(), right = 2 * size.width) {
                            this@drawWithContent.drawContent()
                        }
                    } else {
                        drawContent()
                    }
                    if (!overVideo && listState.canScrollBackward) {
                        val fade = CHAT_TOP_FADE.toPx()
                        drawRect(
                            Brush.verticalGradient(
                                0f to listBackground,
                                1f to listBackground.copy(alpha = 0f),
                                endY = fade
                            ),
                            size = androidx.compose.ui.geometry.Size(size.width, fade)
                        )
                    }
                }
                // Inside the fade, which is the page's own colour: only the
                // messages go through the channel's filter.
                .colorMatrixLayer(chatFilter)
                // Swallowing Up/Down here (rather than relying on every
                // ChatRow's clickable bits somehow not being focusable) is
                // what actually guarantees this: it stops D-pad focus from
                // ever entering the list in the first place, so there is
                // nothing here for Compose's default arrow-key focus search
                // to land on or scroll into view.
                .then(
                    if (!messagesFocusable) {
                        // Swallow both phases of Up/Down unconditionally —
                        // not just KeyUp — so nothing here ever gets a
                        // chance to treat the press as a focus-search or
                        // scroll trigger.
                        Modifier.onPreviewKeyEvent { event ->
                            event.key == Key.DirectionUp || event.key == Key.DirectionDown
                        }
                    } else {
                        Modifier
                    }
                ),
            // Over video, a few messages sit at the bottom, by the box, not
            // at the top of an empty column.
            verticalArrangement = if (overVideo) Arrangement.Bottom else Arrangement.Top,
            contentPadding = if (overVideo) {
                // A little more on the screen's edge than the video's.
                PaddingValues(
                    start = if (overVideoAtEnd) 8.dp else 12.dp,
                    end = if (overVideoAtEnd) 12.dp else 8.dp,
                    top = 4.dp,
                    bottom = 4.dp
                )
            } else {
                PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            }
        ) {
            items(
                count = messages.size,
                key = { messages[it].seq },
                contentType = { if (messages[it].isServerMessage) "server" else "user" }
            ) { index ->
                val msg = messages[index]
                // A message straight after one of the same person's goes
                // under it without their name again, like Discord; see
                // continuesGroup. The gap between people is the wider one.
                // Off in Settings (a phone's; TV always does it), every
                // message has its name.
                val continues = groupMessages && continuesGroup(messages.getOrNull(index - 1), msg)
                val nameColor = remember(msg.username, msg.modFlair, nameColors, listBackground) {
                    chatNameColor(msg.username, msg.modFlair, nameColors, listBackground)
                }
                // Fade old messages: faded back on its own layer, each thing
                // in it drawn faded, as the list's opacity is (below).
                val ageAlpha = if (!fades) null else {
                    rememberAgeAlpha(msg, fadeClock, allBright, faded = if (isTv) TV_FADED_ALPHA else FADED_ALPHA)
                }
                ChatRow(
                    msg = msg,
                    nameColor = nameColor,
                    // Not on PMs: the website's PMs aren't chat-msg- lines.
                    flair = if (msg.isPm || msg.isServerMessage) null else nameFlairs.forName(msg.username),
                    continuesGroup = continues,
                    animateText = index >= messages.size - ANIMATED_TEXT_NEWEST,
                    modifier = Modifier.padding(
                        top = when {
                            overVideo -> hybridGapAbove(messages, index, groupMessages)
                            index == 0 -> 0.dp
                            continues -> 2.dp
                            else -> 8.dp
                        }
                    ).then(
                        if (ageAlpha == null) {
                            Modifier
                        } else {
                            Modifier.graphicsLayer {
                                alpha = ageAlpha.value
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            }
                        }
                    ),
                    showEmotes = showEmotes,
                    emotes = emotes,
                    // (Nothing goes in the box while it can't be typed in.)
                    onUsernameClick = { name -> if (canSend) draft = draft.insertReply(name) },
                    onLinkClick = { url -> openInBrowser(context, url) },
                    overVideo = overVideo,
                    overVideoAtEnd = overVideoAtEnd,
                    // Tapping an emote someone already posted drops the same
                    // shortcode into the draft as picking it from the emote
                    // picker would — a quick way to reuse one you just saw.
                    onEmoteClick = { code -> if (canSend) draft = draft.insertAtCursor(code) },
                    // TV: the username's own clickable is what was actually
                    // grabbing D-pad focus out from under Up/Down swallowing
                    // above — that only stops key events that reach the list
                    // as an ancestor of the focused node, which isn't the
                    // case when focus is sitting in the input field just
                    // below it. Dropping the modifier entirely here (rather
                    // than trying to keep it clickable-but-unfocusable) is
                    // also just correct: there's no touch to tap a name with
                    // on TV in the first place.
                    usernameClickable = messagesFocusable,
                    // TV: same reasoning as usernameClickable just above —
                    // no tap to reveal a spoiler with on TV, and a D-pad has
                    // no real equivalent of one, so spoilers there just show
                    // as normal text instead of hidden-until-tapped. Reuses
                    // messagesFocusable rather than a separate isTv flag
                    // since the two have always meant the same thing here.
                    revealSpoilers = !messagesFocusable,
                    mentionRegex = mentionRegex,
                    localName = highlightName,
                    onPmReply = onStartPm
                )
            }
        }
        // The snow's top part, over the fade (see above), so it falls in
        // plain view there too; each flake drawn by one part or the other.
        if (fading) SnowLayer(snow, Modifier.matchParentSize(), until = CHAT_TOP_FADE)
        // Qualified: inside a Box inside a Column, the bare name resolves to
        // ColumnScope's version, which can't be called from the Box.
        androidx.compose.animation.AnimatedVisibility(
            visible = showJump,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
        ) {
            FilledTonalButton(
                onClick = {
                    following = true
                    scope.launch { if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex) }
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Jump to latest")
            }
        }
        }
    }

    // Who the box sends privately to, and the way back to public chat.
    val pmStrip: @Composable () -> Unit = {
        if (pmTarget != null) {
            Row(
                Modifier.fillMaxWidth()
                    .then(
                        // Over video, a rounded strip just above the box,
                        // in line with it, rather than a band edge to edge.
                        if (overVideo) {
                            Modifier.padding(start = 8.dp, end = 10.dp, top = 6.dp)
                                .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f), RoundedCornerShape(14.dp))
                        } else {
                            Modifier.background(MaterialTheme.colorScheme.tertiaryContainer)
                        }
                    )
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.MailOutline, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Private message to $pmTarget",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onCancelPm) {
                    Icon(
                        Icons.Default.Close, contentDescription = "Back to public chat",
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }

    // What the box says while it's empty.
    val placeholderText = when {
        hold != null -> hold
        pmTarget != null -> "Message $pmTarget privately"
        else -> "Message"
    }
    // ↓ to the left of ↑, so ↑ stays where it is to be tapped again and
    // again.
    val recallButtons: (@Composable () -> Unit)? = if (!canRecall) null else {
        {
            Row {
                if (recalling != null) {
                    IconButton(onClick = ::recallNewer, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next message you sent")
                    }
                }
                IconButton(
                    onClick = ::recallOlder,
                    enabled = (recalling ?: sent.size) > 0,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous message you sent")
                }
            }
        }
    }
    val fieldModifier = Modifier
        .focusRequester(inputFocus)
        .onFocusChanged { inputFocused = it.isFocused }
        // A keyboard's Up and Down do the same, as on the website.
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || !canRecall) false
            else when (event.key) {
                Key.DirectionUp -> { recallOlder(); true }
                Key.DirectionDown -> if (recalling != null) { recallNewer(); true } else false
                else -> false
            }
        }
        .then(inputFieldModifier)

    if (overVideo) {
        val tapOutside by rememberUpdatedState(onTapOutside)
        // The box in use but empty, and untouched for a while (tapped into,
        // or a PM started, and nothing typed): it's put away, keyboard and
        // all, as a tap beside it would. Anything typed, or the cursor
        // moved, starts the wait again; something typed and not sent keeps
        // it, as the emote sheet being up does.
        LaunchedEffect(inputFocused, draft, showEmotePicker) {
            if (!inputFocused || draft.text.isNotEmpty() || showEmotePicker) return@LaunchedEffect
            delay(HYBRID_BOX_IDLE_MS.milliseconds)
            focusManager.clearFocus()
        }
        // A physical keyboard, with nothing being typed in: a key that types
        // something puts it in the box, and the box in use, so the rest
        // follows it there; Enter just puts the box in use. Not a shortcut,
        // nor Space. Not on TV, whose remote has keys that type (its number
        // keys) without meaning to write anything: ↓ goes to the box there.
        if (!isTv) UnhandledKeys { event ->
            if (event.action != AndroidKeyEvent.ACTION_DOWN || !canSend || inputFocused) return@UnhandledKeys false
            if (event.keyCode == AndroidKeyEvent.KEYCODE_ENTER || event.keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER) {
                if (!event.hasNoModifiers()) return@UnhandledKeys false
            } else {
                val typed = typedText(event.getUnicodeChar(event.metaState), event.isCtrlPressed || event.isMetaPressed)
                    ?: return@UnhandledKeys false
                draft = draft.typedIn(typed).withinChatLimit(draft)
            }
            runCatching { inputFocus.requestFocus() }
            true
        }
        // The messages' text size (Settings), emotes and all: they're sized
        // in sp, so going by the font scale here.
        val density = LocalDensity.current
        val chatDensity = remember(density, overVideoTextScale) {
            if (overVideoTextScale == 1f) density else Density(density.density, density.fontScale * overVideoTextScale)
        }
        Box(modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalDensity provides chatDensity) {
                messageList(
                    // Its whole side, top to bottom (above the keyboard while
                    // it's up): the box (below) never reaches it.
                    Modifier.align(if (overVideoAtEnd) Alignment.BottomEnd else Alignment.BottomStart)
                        .fillMaxHeight()
                        .hybridChatWidth()
                        .imePadding()
                        .padding(vertical = 8.dp)
                        // A tap between or round messages (not on one) is a tap
                        // on the video: the keyboard goes, and the controls come
                        // up or go, as they would anywhere else on it.
                        .pointerInput(Unit) {
                            detectTapGestures {
                                focusManager.clearFocus()
                                tapOutside()
                            }
                        }
                        // Each thing drawn faded on its own, rather than the list
                        // drawn whole into a buffer of its own first.
                        .graphicsLayer {
                            alpha = overVideoOpacity
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                )
            }
            // Over video: one see-through pill with everything in it (emotes,
            // the text, recall, send), in the middle of the bottom edge,
            // rather than an outlined field and a filled button sitting heavy
            // on the picture. Its edge lights up while it's being typed in;
            // send lights up once there's something to send. Plain shapes and
            // colours: nothing to animate or redraw while it sits there.
            val pill = RoundedCornerShape(22.dp)
            val canSendNow = canSend && !coolingDown && draft.text.isNotBlank()
            // Sent: the keyboard goes down and the box with it, rather than the
            // box sitting there focused, its cursor blinking, until Back.
            fun sendFromBox() {
                onSend(draft.text)
                draft = TextFieldValue("")
                recalled = null
                focusManager.clearFocus()
            }
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .hybridBoxWidth()
                    .imePadding()
            ) {
                Column(Modifier.fillMaxWidth().graphicsLayer { alpha = boxAlpha.value }) {
                    pmStrip()
                    Row(
                        // More room underneath while the keyboard is up, for the
                        // cursor's handle, as the usual box below.
                        Modifier.fillMaxWidth()
                            .padding(
                                start = 8.dp, end = 10.dp, top = 6.dp,
                                bottom = if (WindowInsets.isImeVisible) 16.dp else 8.dp
                            )
                            .background(Color.Black.copy(alpha = if (inputFocused) 0.6f else 0.4f), pill)
                            .border(
                                1.dp,
                                if (inputFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f),
                                pill
                            )
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (boxLeading != null) {
                            boxLeading()
                        } else if (emotes.all.isNotEmpty() && showEmotePickerButton) {
                            IconButton(onClick = { showEmotePicker = true }, enabled = canSend, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    Icons.Default.Mood, contentDescription = "Emotes",
                                    tint = Color.White.copy(alpha = if (canSend) 0.7f else 0.3f), modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Spacer(Modifier.width(12.dp))
                        }
                        BasicTextField(
                            value = draft,
                            // No longer than the server lets a message be (see ChatDraft).
                            onValueChange = { draft = it.withinChatLimit(draft) },
                            enabled = canSend || stopAtBox,
                            readOnly = !canSend,
                            // A few lines at most: there's less height to spare.
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            // On TV the remote comes to the box first (↓), and
                            // OK brings the keyboard up: up at once, it would
                            // take the remote's next presses for itself.
                            keyboardOptions = KeyboardOptions(
                                imeAction = ImeAction.Send,
                                showKeyboardOnFocus = if (isTv) false else null
                            ),
                            keyboardActions = KeyboardActions(onSend = {
                                // Held while the server isn't taking messages; kept typed.
                                if (canSend && !coolingDown) sendFromBox()
                            }),
                            decorationBox = { field ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (draft.text.isEmpty()) {
                                        Text(
                                            placeholderText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color.White.copy(alpha = 0.5f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    field()
                                }
                            },
                            modifier = Modifier.weight(1f).padding(vertical = 11.dp).then(fieldModifier)
                        )
                        recallButtons?.invoke()
                        IconButton(
                            onClick = { sendFromBox() },
                            enabled = canSendNow,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send, contentDescription = "Send",
                                tint = if (canSendNow) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                // Its place, while it's put away: a tap there is a tap on the
                // video like any other (the box comes up with the controls),
                // and doesn't reach the box's buttons, there but unseen. Not
                // on TV, where there's no tapping, and where it would only be
                // something unseen for the remote to land on.
                if (!boxShown && !isTv) {
                    Spacer(
                        Modifier.matchParentSize().clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClickLabel = "Show the controls and the message box"
                        ) { tapOutside() }
                    )
                }
            }
        }
    } else {
        Column(modifier.fillMaxSize()) {
            if (drinkCount > 0) DrinkBar(drinkCount)
            messageList(Modifier.weight(1f).fillMaxWidth())
            HorizontalDivider()
            pmStrip()
            Row(
                // The one place this panel actually needs to react to the
                // keyboard — see this composable's note on imePadding() further
                // up. Scoped to just this row rather than the whole panel, right
                // where the padding needs to land: directly between this row and
                // the keyboard, with nothing else in between. Bottom padding is
                // wider while the keyboard is up (16dp): the text cursor's drag
                // handle draws a bit below the cursor line and gets clipped at
                // the keyboard's top edge with less. With the keyboard down
                // there's nothing to clip, so the row sits close to the bar
                // below (the field has plenty of air of its own) and the chat
                // gets the space.
                Modifier.fillMaxWidth().imePadding()
                    .padding(
                        start = 12.dp, end = 12.dp,
                        bottom = if (WindowInsets.isImeVisible) 16.dp else 2.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (emotes.all.isNotEmpty() && showEmotePickerButton) {
                    IconButton(onClick = { showEmotePicker = true }, enabled = canSend) {
                        Icon(
                            Icons.Default.Mood, contentDescription = "Emotes",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (canSend) 1f else 0.38f)
                        )
                    }
                }
                OutlinedTextField(
                    value = draft,
                    // No longer than the server lets a message be (see ChatDraft).
                    onValueChange = { draft = it.withinChatLimit(draft) },
                    placeholder = {
                        Text(placeholderText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    enabled = canSend || stopAtBox,
                    readOnly = !canSend,
                    // Grows with the draft instead of staying pinned to one line
                    // and scrolling the typed text sideways out of view — capped
                    // so a genuinely long paste can't take over the screen; still
                    // scrolls internally past that, same as any other multi-line
                    // field. imeAction = Send below still shows the ordinary
                    // "send" key instead of a return/newline glyph and fires
                    // onSend the same as before, so hitting enter still sends
                    // rather than adding a line — this only changes what happens
                    // while there's more text than fits on one line.
                    maxLines = 5,
                    shape = RoundedCornerShape(24.dp),
                    trailingIcon = recallButtons,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        // Held while the server isn't taking messages; kept typed.
                        if (canSend && !coolingDown) { onSend(draft.text); draft = TextFieldValue(""); recalled = null }
                    }),
                    modifier = Modifier.weight(1f).then(fieldModifier)
                )
                FilledIconButton(
                    onClick = { onSend(draft.text); draft = TextFieldValue(""); recalled = null },
                    enabled = canSend && !coolingDown && draft.text.isNotBlank(),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }

    if (showEmotePicker) {
        // Not the pictures the channel's CSS hides (see EmoteEffects.hiddenImages).
        val pickable = remember(emotes) {
            val hidden = emotes.effects.hiddenImages
            if (hidden.isEmpty()) emotes.all else emotes.all.filterNot { resolveMediaUrl(it.image) in hidden }
        }
        EmotePicker(
            emotes = pickable,
            recent = remember(recentEmotes, pickable) {
                val byName = pickable.associateBy { it.name }
                recentEmotes.mapNotNull(byName::get)
            },
            onPick = { name -> draft = draft.insertAtCursor(name) },
            onDismiss = { showEmotePicker = false }
        )
    }
}

/**
 * The website's own rule for highlighting a message (util.js highlightsMe):
 * the user's name as a whole word, any case. Hyphens count as part of a name
 * here, since CyTube usernames can contain them and \b would treat "bob"
 * as mentioned in "bob-bot".
 */
internal fun buildMentionRegex(name: String): Regex =
    Regex("(?<![\\w-])" + Regex.escape(name) + "(?![\\w-])", RegexOption.IGNORE_CASE)

/**
 * Click-to-reply, matching the site: the username plus a colon is inserted at
 * the cursor and nothing is sent. Existing input is preserved.
 */
private fun TextFieldValue.insertReply(username: String): TextFieldValue =
    insertAtCursor("$username: ")

private fun TextFieldValue.insertAtCursor(fragment: String): TextFieldValue {
    val at = selection.start.coerceIn(0, text.length)
    val needsSpace = at > 0 && !text[at - 1].isWhitespace()
    val insert = (if (needsSpace) " " else "") + fragment
    val next = text.substring(0, at) + insert + text.substring(at)
    val caret = at + insert.length
    return TextFieldValue(next, TextRange(caret)).withinChatLimit(this)
}

/** This edit of [before] as the chat box takes it: no longer than a
 *  message may be, keeping as much of what was put in as fits (see
 *  ChatDraft.fit). */
private fun TextFieldValue.withinChatLimit(before: TextFieldValue): TextFieldValue =
    ChatDraft.fit(before.text, text)?.let { (fitted, cursor) -> TextFieldValue(fitted, TextRange(cursor)) } ?: this

/**
 * Links always leave the app. The in-app WebView is for players only.
 * Internal rather than private so the channel notice (MotdSection in
 * ChannelScreen.kt) can send its links to the browser the same way chat does.
 */
internal fun openInBrowser(context: Context, url: String) {
    // url is untrusted here — it can come straight from another member's
    // chat message or a channel's MOTD. Only ever hand the system a plain
    // web link; anything else (a scheme registered by some other installed
    // app, tel:, sms:, market:, etc.) gets dropped rather than launched.
    val scheme = url.toUri().scheme?.lowercase()
    if (scheme != "http" && scheme != "https") {
        Log.w("CyTube", "Refusing to open link with untrusted scheme: $scheme")
        return
    }
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure { Log.w("CyTube", "No handler for chat link") }
}

/**
 * Everything NekoChatOverlay remembers, hoisted out and owned by the caller
 * (ChannelScreen) instead of the overlay itself. The overlay now has two call
 * sites — the fullscreen player's chrome and the windowed player above the
 * chat panel — and the same on/off switch drives both, so going into or out
 * of fullscreen unmounts one call site and mounts the other rather than
 * leaving a single one in place. If each call site remembered its own state
 * the way the old single-call-site version did, that swap would look exactly
 * like "just turned on" to the new mount: the one-time catch-up burst would
 * fire again and replay the same handful of messages. Passing one shared
 * instance to both call sites (created once, in ChannelScreen, for the whole
 * time the overlay stays switched on) is what makes the swap invisible.
 */

class NekoOverlayState {
    val active = mutableStateListOf<FlyingComment>()
    var lastSpawnedSeq = -1L
    var nextId = 0L

    /** Which lane each comment flies in, and which waiting message goes
     *  next: see [NekoLanes]. */
    val lanes = NekoLanes()
    var hasCaughtUp = false

    /** Messages waiting for a lane to free up. At most NEKO_MAX_QUEUE:
     *  under spam the oldest waiting ones are dropped (see [trimPending]) so
     *  the overlay stays close to live chat instead of falling minutes
     *  behind. A gap (the app coming back from the background) is also
     *  capped on arrival; see NEKO_MAX_BURST. The chat panel itself always
     *  shows everything. */
    val pending = ArrayDeque<ChatMessage>()

    fun trimPending() {
        while (pending.size > NEKO_MAX_QUEUE) pending.removeFirst()
    }

    /** Wakes the drain loop in [NekoChatOverlay] the instant something is
     *  enqueued, instead of polling on a fixed timer. */
    val wakeSignal = Channel<Unit>(Channel.CONFLATED)
}

/**
 * Niconico-style "danmaku" comments: each new chat message flies across the
 * screen right-to-left as its own line, rather than sitting in a fixed list.
 * No background box (transparent — text alone, readable via its own outline
 * glow rather than a scrim behind it), no username (message text only, same
 * as the real Niconico), and nothing on it responds to touch. Reuses
 * ChatHtml's render/inline-emote pipeline (and its cache) so this costs
 * nothing beyond what the real chat panel already pays.
 *
 * Only messages that arrive while this is on screen fly — turning it on
 * doesn't dump the whole existing backlog across the video at once. `state`
 * is shared with (and outlives) whichever other call site of this composable
 * is currently unmounted — see [NekoOverlayState].
 */
@Composable
fun NekoChatOverlay(
    messages: ImmutableList<ChatMessage>,
    showEmotes: Boolean,
    emotes: EmoteSet,
    state: NekoOverlayState,
    modifier: Modifier = Modifier,
    /** Settings' Nico chat "Emotes only": each comment flies just its
     *  emotes, and one with none doesn't fly. */
    emotesOnly: Boolean = false,
    /** Settings' Nico chat "Text only": each comment flies just its text,
     *  and one that's only emotes doesn't fly. Never on with [emotesOnly]. */
    textOnly: Boolean = false,
    /** Settings' Nico chat "Emote opacity": how solid the comments' emotes are,
     *  0.1 to 1. The text is always solid. */
    emoteOpacity: Float = 1f,
    /** Settings' Nico chat "Speed": 2 crosses in half the time, 0.5 in twice. */
    speed: Float = 1f,
    /** Spoilers shown rather than hidden: on TV, as its chat shows them.
     *  Must match how each message was drawn ahead as it arrived (see
     *  ChatHtml.prewarm), or every comment is parsed again here, on the main
     *  thread. */
    revealSpoilers: Boolean = false,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val laneHeightPx = remember(density) { with(density) { NEKO_LANE_HEIGHT.roundToPx() } }
        val gapPx = remember(density) { with(density) { NEKO_MIN_GAP_DP.dp.toPx() } }
        val maxLanesByHeight = remember(maxHeight) {
            (maxHeight / NEKO_LANE_HEIGHT).toInt().coerceAtLeast(1)
        }
        val laneCount = remember(maxLanesByHeight) { maxLanesByHeight.coerceAtMost(NEKO_MAX_LANES) }

        SideEffect {
            if (!state.hasCaughtUp && state.lastSpawnedSeq == -1L) {
                state.lastSpawnedSeq = messages.lastOrNull()?.seq ?: -1L
            }
        }

        // A one-time, staggered replay of whatever's already in the buffer,
        // so turning this on in a quiet channel shows something at once
        // rather than a blank screen that looks like "it does nothing". hasCaughtUp is
        // what keeps this to exactly once per on-cycle rather than once per
        // mount — see [NekoOverlayState].
        LaunchedEffect(state) {
            if (state.hasCaughtUp) return@LaunchedEffect
            state.hasCaughtUp = true
            val catchUp = messages.filter { flies(it, showEmotes, emotes, emotesOnly, textOnly, revealSpoilers) }.takeLast(NEKO_CATCHUP_COUNT)
            for (msg in catchUp) {
                state.pending.addLast(msg)
            }
            if (catchUp.isNotEmpty()) {
                state.wakeSignal.trySend(Unit)
            }
        }

        // Fresh arrivals are enqueued here and drained smoothly. Normally
        // that's a message or two at a time. After the app has been in the
        // background it's everything said meanwhile (this effect doesn't run
        // while the app is out of sight) — hundreds on a busy channel, which
        // took minutes to fly past — so only the latest NEKO_MAX_BURST of a
        // gap like that are shown.
        LaunchedEffect(messages) {
            val fresh = ArrayList<ChatMessage>()
            for (i in messages.indices.reversed()) {
                val m = messages[i]
                if (m.seq <= state.lastSpawnedSeq) break
                if (fresh.size >= NEKO_MAX_BURST) break
                if (flies(m, showEmotes, emotes, emotesOnly, textOnly, revealSpoilers)) fresh.add(m)
            }
            fresh.reverse()
            for (msg in fresh) {
                state.pending.addLast(msg)
            }
            state.trimPending()
            if (fresh.isNotEmpty()) state.wakeSignal.trySend(Unit)
            if (messages.isNotEmpty()) state.lastSpawnedSeq = messages.last().seq
        }

        // Drains the queue using continuous non-collision lane allocation
        // (see NekoLanes): comments trail each other in each lane with safe
        // margins, at a steady, comfortable reading pace, in lanes picked at
        // random. The loop below runs for as long as the overlay is up; read
        // these through state so its width estimates follow emote changes.
        val currentShowEmotes by rememberUpdatedState(showEmotes)
        val currentEmotes by rememberUpdatedState(emotes)
        val currentEmotesOnly by rememberUpdatedState(emotesOnly)
        val currentTextOnly by rememberUpdatedState(textOnly)
        val currentRevealSpoilers by rememberUpdatedState(revealSpoilers)
        val currentSpeed by rememberUpdatedState(speed)
        // Each waiting message's estimated width, by seq, worked out once:
        // the loop looks at every waiting message each time round, not just
        // the first. Started afresh when the emote settings change the
        // estimates.
        val widthCache = remember(showEmotes, emotes, emotesOnly, textOnly, revealSpoilers) { HashMap<Long, Float>() }
        val currentWidthCache by rememberUpdatedState(widthCache)
        LaunchedEffect(state, laneCount, screenWidthPx) {
            while (true) {
                if (state.pending.isEmpty()) {
                    state.wakeSignal.receive()
                    continue
                }
                val now = SystemClock.uptimeMillis()
                val widths = currentWidthCache
                val waiting = state.pending.map { msg ->
                    val widthPx = widths.getOrPut(msg.seq) {
                        estimateCommentWidthPx(msg, currentShowEmotes, currentEmotes, currentEmotesOnly, currentTextOnly, currentRevealSpoilers, density)
                    }
                    LaneCandidate(widthPx, (screenWidthPx + widthPx) / nekoDurationMs(screenWidthPx + widthPx, currentSpeed))
                }
                // Forget the ones that have flown or been dropped.
                if (widths.size > waiting.size) widths.keys.retainAll(state.pending.mapTo(HashSet()) { it.seq })

                when (val pick = state.lanes.pick(now, waiting, laneCount, gapPx, screenWidthPx, NEKO_SPAWN_STAGGER_MS)) {
                    is LanePick.Fly -> {
                        val msg = state.pending.removeAt(pick.index)
                        val comment = waiting[pick.index]
                        val durationMs = nekoDurationMs(screenWidthPx + comment.widthPx, currentSpeed)
                        state.lanes.add(
                            pick.lane,
                            LaneOccupant(
                                spawnAtMs = now,
                                speedPxPerMs = comment.speedPxPerMs,
                                widthPx = comment.widthPx,
                                clearAtMs = now + durationMs
                            )
                        )
                        state.active.add(
                            FlyingComment(
                                id = state.nextId++,
                                msg = msg,
                                lane = pick.lane,
                                widthPx = comment.widthPx,
                                durationMs = durationMs,
                                spawnAtMs = now
                            )
                        )
                        // Gentle stagger so consecutive comments stream in with pleasant pacing
                        delay(NEKO_SPAWN_STAGGER_MS.milliseconds)
                    }
                    is LanePick.Wait -> withTimeoutOrNull(pick.ms.milliseconds) { state.wakeSignal.receive() }
                }
            }
        }

        state.active.forEach { comment ->
            key(comment.id) {
                FlyingCommentItem(
                    comment = comment,
                    laneHeightPx = laneHeightPx,
                    screenWidthPx = screenWidthPx,
                    showEmotes = showEmotes,
                    emotes = emotes,
                    emotesOnly = emotesOnly,
                    textOnly = textOnly,
                    emoteOpacity = emoteOpacity,
                    revealSpoilers = revealSpoilers,
                    onFinished = { state.active.remove(comment) }
                )
            }
        }
    }
}

// Not private: NekoOverlayState.active (public, so ChannelScreen can hoist
// and share it) is a list of these, and a public property can't expose a
// private type.
data class FlyingComment(
    val id: Long,
    val msg: ChatMessage,
    val lane: Int,
    val widthPx: Float,
    val durationMs: Int,
    /** SystemClock.uptimeMillis() when it set off — so a comment that's
     *  drawn afresh (switching in or out of fullscreen, rotating) carries on
     *  from where it had got to instead of starting again from the right. */
    val spawnAtMs: Long
)

/**
 * Traditional niconico "naka" (scrolling) comments cross the screen in a
 * fixed duration regardless of length — confirmed against danmaku2ass, the
 * reference tool the danmaku community uses to precisely replicate real
 * niconico/bilibili comment movement for burning into video: it moves every
 * scrolling comment across (stageWidth + textWidth) in one fixed
 * "duration_marquee" window, never a length-dependent one. That fixed window
 * is exactly why a longer comment visibly moves FASTER on the real site —
 * it has farther to travel in the very same time — which is the "traditional
 * nico speed" this emulates.
 */
private const val NEKO_BASELINE_DURATION_MS = 3_755

/**
 * Speed ceiling — a safety net so exceptionally long messages (which CyTube
 * permits without length caps) cross at a readable, stretched-out duration
 * rather than speeding past unreadably.
 */
private const val NEKO_MAX_SPEED_PX_PER_MS = 0.95634f

/** Absolute upper bound alongside the speed ceiling above. */
private const val NEKO_MAX_DURATION_MS = 11_265

/** Minimum horizontal clearance in dp between consecutive comments in the same lane. */
private const val NEKO_MIN_GAP_DP = 24

/** Inter-spawn stagger delay in ms to prevent simultaneous multi-lane vertical walls. */
private const val NEKO_SPAWN_STAGGER_MS = 75L

/** Vertical space each flying line gets. */
private val NEKO_LANE_HEIGHT = 34.dp

/** Maximum number of concurrent comment lanes on screen. */
private const val NEKO_MAX_LANES = 12

/** How many already-buffered messages replay immediately when the overlay
 *  is turned on. */
private const val NEKO_CATCHUP_COUNT = 5
/** Most new messages queued in one go — see the LaunchedEffect(messages). */
private const val NEKO_MAX_BURST = 20
/** Most messages waiting to fly at once — see NekoOverlayState.pending. */
private const val NEKO_MAX_QUEUE = 30

/** A comment as it flies: links left out, as nobody can tap one; only its
 *  emotes when [emotesOnly], or only its text when [textOnly] (both of which
 *  need emotes shown at all: otherwise they're text anyway). A /me's name is
 *  part of its text. */
private fun nekoRendered(
    msg: ChatMessage,
    showEmotes: Boolean,
    emotes: EmoteSet,
    emotesOnly: Boolean,
    textOnly: Boolean,
    revealSpoilers: Boolean
): ChatHtml.Rendered {
    val rendered = ChatHtml.withoutLinks(
        ChatHtml.render(
            msg.html, msg.addClass == "greentext", Color.Unspecified, showEmotes, emotes,
            revealSpoilers = revealSpoilers, spoiler = msg.addClass == "spoiler"
        )
    )
    val flying = when {
        emotesOnly && showEmotes -> return ChatHtml.emotesOnly(rendered)
        textOnly && showEmotes -> ChatHtml.textOnly(rendered)
        else -> rendered
    }
    if (!msg.action || flying.text.isBlank()) return flying
    return flying.copy(text = actionName(msg, emotes.effects) + flying.text, soloEmoteCount = 0)
}

/** Never PMs: this flies messages across the video for anyone looking at
 *  the screen (a TV, a screen share). Nor one that's only a link, which
 *  would fly past as nothing. */
private fun flies(
    msg: ChatMessage,
    showEmotes: Boolean,
    emotes: EmoteSet,
    emotesOnly: Boolean,
    textOnly: Boolean,
    revealSpoilers: Boolean
): Boolean =
    !msg.isServerMessage && !msg.isPm && nekoRendered(msg, showEmotes, emotes, emotesOnly, textOnly, revealSpoilers).text.isNotBlank()

/** White with a soft black glow instead of a background box. */
private val NEKO_TEXT_STYLE = TextStyle(
    fontSize = 20.sp,
    fontWeight = FontWeight.Bold,
    shadow = Shadow(color = Color.Black, offset = Offset.Zero, blurRadius = 6f)
)

/** Computes duration based on travel distance and speed ceiling. */
internal fun nekoDurationMs(distancePx: Float, speed: Float = 1f): Int {
    val durationFromSpeedLimit = (distancePx / NEKO_MAX_SPEED_PX_PER_MS).roundToInt()
    val atNormalSpeed = durationFromSpeedLimit.coerceIn(NEKO_BASELINE_DURATION_MS, NEKO_MAX_DURATION_MS)
    // Settings' speed: all of it scaled, so a long comment still goes faster than a short one.
    return (atNormalSpeed / speed.coerceIn(0.25f, 4f)).roundToInt()
}

/** Accurately estimates comment width using ChatHtml's cached parse. */
private fun estimateCommentWidthPx(
    msg: ChatMessage,
    showEmotes: Boolean,
    emotes: EmoteSet,
    emotesOnly: Boolean,
    textOnly: Boolean,
    revealSpoilers: Boolean,
    density: Density
): Float {
    val rendered = nekoRendered(msg, showEmotes, emotes, emotesOnly, textOnly, revealSpoilers)
    val soloEmotePx = with(density) { SOLO_EMOTE_HEIGHT.sp.toPx() }
    val emotePx = with(density) { EMOTE_HEIGHT.sp.toPx() }
    val charWidthPx = with(density) { 13.dp.toPx() }

    return if (rendered.soloEmoteCount > 0) {
        rendered.soloEmoteCount * soloEmotePx + with(density) { 8.dp.toPx() }
    } else {
        val textWidth = rendered.text.length * charWidthPx
        val emoteWidth = rendered.imageUrls.size * (emotePx + with(density) { 4.dp.toPx() })
        (textWidth + emoteWidth + with(density) { 16.dp.toPx() }).coerceAtLeast(with(density) { 24.dp.toPx() })
    }
}

@Composable
private fun FlyingCommentItem(
    comment: FlyingComment,
    laneHeightPx: Int,
    screenWidthPx: Float,
    showEmotes: Boolean,
    emotes: EmoteSet,
    emotesOnly: Boolean,
    textOnly: Boolean,
    emoteOpacity: Float,
    revealSpoilers: Boolean,
    onFinished: () -> Unit
) {
    val rendered = remember(comment.id) { nekoRendered(comment.msg, showEmotes, emotes, emotesOnly, textOnly, revealSpoilers) }
    val solo = rendered.soloEmoteCount > 0
    val emoteHeight = if (solo) SOLO_EMOTE_HEIGHT else EMOTE_HEIGHT
    // Its emotes as see-through as Settings has them; changed while it
    // flies, it follows.
    val emotesAt = inlineEmotes(rendered.imageUrls, emoteHeight, rendered.fx)
    val inline = remember(emotesAt, emoteOpacity) { emotesAt.withAlpha(emoteOpacity) }

    // Its real width once laid out (the lane was picked on an estimate).
    var measuredWidthPx by remember(comment.id) { mutableFloatStateOf(comment.widthPx) }

    // Where it should be by now, from when it set off: the same share of its
    // journey across whatever width this overlay has, so a comment drawn
    // afresh (switching in or out of fullscreen, rotating) carries on where
    // it was. It travels its real width off the left edge, not the estimate:
    // otherwise one wider than estimated (CJK text, emoji) was removed with
    // its end still on screen.
    fun progressNow(): Float =
        ((SystemClock.uptimeMillis() - comment.spawnAtMs).toFloat() / comment.durationMs).coerceIn(0f, 1f)
    var progress by remember(comment.id) { mutableFloatStateOf(progressNow()) }
    LaunchedEffect(comment.id) {
        while (true) {
            val p = progressNow()
            progress = p
            if (p >= 1f) break
            withFrameMillis { }
        }
        onFinished()
    }

    ChatText(
        text = rendered.text,
        inlineContent = inline,
        overVideo = true,
        style = NEKO_TEXT_STYLE,
        color = Color.White,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible,
        // The text's own width: the laid-out size is capped at the
        // overlay's width, and a long comment runs past it.
        onTextLayout = { layout -> measuredWidthPx = layout.multiParagraph.maxIntrinsicWidth },
        modifier = Modifier
            // Text always goes over emotes. A message that's only emotes is
            // taller than its lane and reaches into the next one, so every
            // comment with text is drawn above those, whichever lane each is
            // in and whichever set off first. (An emote in a message with
            // text is only a little taller than the text.)
            .zIndex(if (solo) 0f else 1f)
            .graphicsLayer {
                // Read here, while drawing: each frame only moves the layer.
                val width = maxOf(measuredWidthPx, comment.widthPx)
                translationX = screenWidthPx - progress * (screenWidthPx + width)
                translationY = (laneHeightPx * comment.lane).toFloat()
            }
    )
}

/**
 * Browse the room's live emote set and drop codes into the input. Mirrors the
 * official emote list panel, minus the desktop table.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmotePicker(
    emotes: List<Emote>,
    /** The ones you've used lately, newest first: a row of them at the top. */
    recent: List<Emote> = emptyList(),
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(emotes, query) {
        if (query.isBlank()) emotes
        else emotes.filter { it.name.contains(query, ignoreCase = true) }
    }
    // A channel can have thousands of custom emotes. LazyVerticalGrid already
    // only composes what's on screen, but showing all of them at once still
    // means a long fling scrolls through thousands of Coil requests getting
    // fired off in a hurry, and the full list is just a lot to browse blind.
    // Paging keeps the working set small and lets a search narrow it further
    // — resets whenever the filter text changes, so a new search starts from
    // its own first page rather than wherever scrolling had gotten to.
    var visibleCount by remember(query) { mutableIntStateOf(EMOTE_PAGE_SIZE) }
    val page = remember(shown, visibleCount) { shown.take(visibleCount) }
    val tilePx = with(LocalDensity.current) { 48.dp.roundToPx() }.coerceAtLeast(1)

    ModalBottomSheet(onDismissRequest = onDismiss, properties = ChannelSheetProperties) {
        Column(Modifier.fillMaxHeight(0.7f)) {
            Text(
                if (shown.size == emotes.size) "Channel emotes (${emotes.size})"
                else "Channel emotes (${shown.size} of ${emotes.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)
            )
            // Your usual ones first, a tap away (not while filtering: what
            // that finds is all in the grid).
            if (recent.isNotEmpty() && query.isBlank()) {
                Text(
                    "Recent",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    items(recent, key = { "${it.name}_${it.image}" }) { emote ->
                        EmoteTile(emote, tilePx, onPick, Modifier.width(88.dp))
                    }
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(88.dp),
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                gridItems(page, key = { "${it.name}_${it.image}" }) { emote ->
                    EmoteTile(emote, tilePx, onPick)
                }

                if (visibleCount < shown.size) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(
                            onClick = { visibleCount += EMOTE_PAGE_SIZE },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        ) {
                            Text("Show more (${shown.size - visibleCount} remaining)")
                        }
                    }
                }
            }
        }
    }
}

/** A message of yours brought back into the chat box (see ChatPanel): from
 *  which conversation, which of them, and what it said. */
internal class Recalled(val conversation: String, val index: Int, val text: String)

/**
 * What's in the message box, for every chat of a channel's to share: under
 * the video, over it (hybrid chat), and TV's own view. Each is a ChatPanel of
 * its own, gone when another takes its place, and a half-typed message went
 * with it: tilting the phone into fullscreen was enough.
 *
 * For this visit only, and not saved with the screen for when Android has
 * closed the app meanwhile: who a private message was going to isn't kept
 * then (ChannelUiState.pmTarget), so half of one would come back in the box
 * for everyone.
 */
@Stable
class ChatBoxState {
    internal var draft by mutableStateOf(TextFieldValue(""))
    internal var recalled by mutableStateOf<Recalled?>(null)
}

/** One emote in the emote sheet: its picture and name. A tap puts it in the
 *  box (never sends it). */
@Composable
private fun EmoteTile(emote: Emote, tilePx: Int, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .padding(6.dp)
            // Insert only. Never send.
            .clickable { onPick(emote.name) }
            .padding(6.dp)
    ) {
        AsyncImage(
            model = remember(emote.image) {
                ImageRequest.Builder(context)
                    // As chat asks for it: an http one over https.
                    .data(resolveMediaUrl(emote.image))
                    .size(Size(tilePx, tilePx))
                    .precision(Precision.INEXACT)
                    .build()
            },
            contentDescription = emote.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            emote.name,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Revealed spoiler indices, saved as an IntArray (see ChatRow). */
private val SPOILER_SET_SAVER = Saver<Set<Int>, IntArray>(
    // Nothing saved for a message with no spoilers opened, or every chat
    // row that ever scrolled away would leave an entry behind.
    save = { if (it.isEmpty()) null else it.toIntArray() },
    restore = { it.toSet() }
)

/** How many emotes the picker shows before "Show more" — a channel with a
 *  few thousand custom emotes shouldn't hand LazyVerticalGrid the whole list
 *  (and a Coil request per tile) the moment the sheet opens. */
private const val EMOTE_PAGE_SIZE = 200

/** How long after someone's message their next one still goes under it
 *  without their name. Longer, and it starts afresh with name and time. */
private const val CHAT_GROUP_MS = 5 * 60_000L

/** How far down from the chat's top edge messages fade in. */
private val CHAT_TOP_FADE = 16.dp

/** Over video: the soft dark shadow under chat's letters (see ChatRow), as
 *  CyTube Plus's: dark and close, a little lower than the letter. */
private val TEXT_SHADOW_COLOR = Color.Black.copy(alpha = 0.95f)
private val TEXT_SHADOW_BLUR = 3.dp
private val TEXT_SHADOW_DROP = 1.dp
/** Over video: the bar down a message's outer side, and a PM's or a
 *  mention's (see ChatRow). */
private val SENDER_BAR_WIDTH = 2.dp
private val HIGHLIGHT_BAR_WIDTH = 3.dp

/**
 * Over video (hybrid chat): what starts a message, "name: ", as on the
 * website and CyTube Plus, in the sender's colour ([color]); on a PM, "name
 * (PM): ". Marked ([CHAT_NAME_TAG]) so a tap on it is a tap on the name.
 */
internal fun chatNamePrefix(
    name: String,
    isPm: Boolean,
    color: Color,
    /** What the channel's CSS adds to the name (see appendFlair). */
    flair: NameFlair? = null,
    background: Color = Color.Black,
    /** What else a command does to it (see nameStyleOf). */
    style: SpanStyle = SpanStyle()
): AnnotatedString = buildAnnotatedString {
    val onLabel = style.background.isSpecified
    withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold).merge(style)) {
        pushStringAnnotation(CHAT_NAME_TAG, name)
        if (onLabel) append("\u00A0")
        appendNameWithFlair(flair?.replacement ?: name, flair, style.background.takeOrElse { background })
        append(if (isPm) " (PM): " else ": ")
        pop()
    }
    if (onLabel) append(" ")
}

/** [shown], with [flair]'s before and after it, drawn as the channel draws
 *  this person's name if it does (a colour or glow it animates is marked as
 *  the first of nameFx's, see animatedChatText). */
private fun AnnotatedString.Builder.appendNameWithFlair(shown: String, flair: NameFlair?, background: Color) {
    if (flair != null && flair.before.isNotEmpty()) {
        appendFlair(flair.before, 'b', background)
        append(" ")
    }
    val look = flair?.look
    if (look == null) {
        append(shown)
    } else {
        if (look.animatesColor) pushStringAnnotation(ChatHtml.TEXT_FX_TAG, "0")
        withStyle(ChatHtml.styleOf(look)) { append(shown) }
        if (look.animatesColor) pop()
    }
    if (flair != null && flair.after.isNotEmpty()) {
        append(" ")
        appendFlair(flair.after, 'a', background)
    }
}

/** Drink calls in cytu.be's own drink colour (its default theme's). */
private val DRINK_COLOR = Color(0xFFFF9900)

/**
 * The count of drink calls since this video started, as the website shows
 * it above the chat while there are any: a moderator's /d in a drinking
 * game. The server counts them, and starts again at 0 with each video.
 */
@Composable
private fun DrinkBar(count: Int) {
    Box(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .border(1.5.dp, DRINK_COLOR, RoundedCornerShape(8.dp))
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "🍺 " + if (count == 1) "1 drink" else "$count drinks",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = DRINK_COLOR
        )
    }
}

/** Unicode's left-to-right mark: what's after it reads on from there. */
private const val LEFT_TO_RIGHT = "\u200E"

/** Marks the name at the start of a message over video (chatNamePrefix), and
 *  of a /me anywhere (actionName). */
internal const val CHAT_NAME_TAG = "cp-name"

/** [msg] goes under [prev] without a name: same person, same kind
 *  (public, or a PM with the same person), soon after; and not one that
 *  always has its name. */
internal fun continuesGroup(prev: ChatMessage?, msg: ChatMessage): Boolean =
    prev != null && !prev.isServerMessage && !msg.isServerMessage && !msg.alwaysNamed &&
        prev.username.equals(msg.username, ignoreCase = true) &&
        prev.isPm == msg.isPm && prev.to == msg.to &&
        msg.timestamp - prev.timestamp in 0..CHAT_GROUP_MS

/** Over video, the gap over the message at [index]: none over the first, nor
 *  under one of the same person's ([group]: see continuesGroup). */
private fun hybridGapAbove(messages: List<ChatMessage>, index: Int, group: Boolean): Dp {
    val msg = messages.getOrNull(index)
    return if (index == 0 || msg == null || (group && continuesGroup(messages[index - 1], msg))) 0.dp else 6.dp
}

/** Soft colours that all read on the chat's dark grey, for names the
 *  channel doesn't colour itself. */
private val CHAT_NAME_PALETTE = listOf(
    0xFF8AB4F8, 0xFFF28B82, 0xFFFDD663, 0xFF81C995,
    0xFFFCAD70, 0xFFC58AF9, 0xFF78D9EC, 0xFFFF8BCB
).map { Color(it) }

/**
 * A name's colour in chat. A staff member's message that carries their rank
 * (ChatMessage.modFlair, their mod hat on) has their rank's colour, as on
 * the website (see NameColors.websiteColor); without it the website doesn't
 * colour staff names in chat either. Everyone else gets one of a few soft
 * colours, always the same one for the same name, so who's talking is easy
 * to follow; one shared colour for the whole channel (`.userlist_item`, or
 * `.username`) would make everyone look alike again, so it's skipped.
 */
private fun chatNameColor(name: String, modFlair: Double?, nameColors: NameColors, background: Color): Color {
    val staff = modFlair?.let(nameColors::websiteColor)
    if (staff != null) return readableOn(Color(staff), background)
    val pick = Math.floorMod(name.lowercase().hashCode(), CHAT_NAME_PALETTE.size)
    return readableOn(CHAT_NAME_PALETTE[pick], background)
}

@Composable
private fun ChatRow(
    msg: ChatMessage,
    /** The name's colour; see chatNameColor. */
    nameColor: Color,
    /** What the channel's CSS adds to the name, or shows instead of it. */
    flair: NameFlair?,
    modifier: Modifier = Modifier,
    /** Whether its text whose colour changes (a channel's rainbow) changes
     *  here; see animatedChatText. */
    animateText: Boolean = true,
    /** Straight after the same person's last message: no name or time. */
    continuesGroup: Boolean,
    showEmotes: Boolean,
    emotes: EmoteSet,
    onUsernameClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    onEmoteClick: (String) -> Unit,
    usernameClickable: Boolean = true,
    /** True on TV — see the call site's own comment. Forces every spoiler in
     *  this row to render as plain, already-visible text; the row's own
     *  `revealedSpoilers` is only ever consulted when this is false. */
    revealSpoilers: Boolean = false,
    mentionRegex: Regex? = null,
    /** Our own name, to tell PMs we sent from ones we received. */
    localName: String? = null,
    /** Tapping a PM's name replies privately to the other person. Null (TV)
     *  leaves PM names like any other. */
    onPmReply: ((String) -> Unit)? = null,
    /** Over video (ChatPanel's overVideo), as CyTube Plus has it: against the
     *  screen's edge, with a bar in the sender's colour down it; the name at
     *  the start of the message ("name: message", as on the website), without
     *  the time; a soft dark shadow under every letter; and links plain text,
     *  as the rest. */
    overVideo: Boolean = false,
    /** Over video: that edge is the end (the right, but in a right-to-left
     *  language), not the start. */
    overVideoAtEnd: Boolean = true
) {
    // Plain-text links: no colour, so none of the link look is added to the
    // parse (see ChatHtml.render), and taps on them are ignored below.
    val linkColor = if (overVideo) Color.Unspecified else MaterialTheme.colorScheme.primary
    // Over video, every letter with a soft dark shadow under it (names and a
    // channel's coloured text too), so it reads over any picture.
    val density = LocalDensity.current
    val shadow = remember(density, overVideo) {
        if (!overVideo) null else with(density) {
            Shadow(TEXT_SHADOW_COLOR, Offset(0f, TEXT_SHADOW_DROP.toPx()), TEXT_SHADOW_BLUR.toPx())
        }
    }
    // Its text's style, set against the screen's edge, and shadowed, over video.
    fun aligned(style: TextStyle) =
        if (overVideo) style.copy(textAlign = if (overVideoAtEnd) TextAlign.End else TextAlign.Start, shadow = shadow) else style
    // Which of THIS message's own spoilers (by index — see ChatHtml.SPOILER_TAG)
    // have been tapped open. Saveable, so scrolling a spoiler off-screen and
    // back doesn't hide it again (the chat list keeps saved state per message
    // key while its row is gone; plain remember was dropped with the row).
    var revealedSpoilers by rememberSaveable(msg.seq, stateSaver = SPOILER_SET_SAVER) {
        mutableStateOf(emptySet())
    }
    val rendered = remember(msg.html, msg.addClass, linkColor, showEmotes, emotes, revealSpoilers, revealedSpoilers) {
        ChatHtml.render(
            msg.html, msg.addClass == "greentext", linkColor, showEmotes, emotes,
            revealSpoilers = revealSpoilers, revealedSpoilers = revealedSpoilers,
            spoiler = msg.addClass == "spoiler"
        )
    }
    // A message that's nothing but emotes gets to actually be seen; one
    // sitting mid-sentence stays at the compact inline size so it doesn't
    // inflate a normal chat row. See ChatHtml.Rendered.soloEmoteCount.
    val emoteHeight = if (rendered.soloEmoteCount > 0) SOLO_EMOTE_HEIGHT else EMOTE_HEIGHT
    val inline = inlineEmotes(rendered.imageUrls, emoteHeight, rendered.fx)

    if (msg.isServerMessage) {
        ChatText(
            rendered.text,
            inlineContent = inline,
            overVideo = overVideo,
            style = aligned(MaterialTheme.typography.bodySmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.fillMaxWidth().padding(vertical = 2.dp)
        )
        return
    }

    // Someone else's public message that mentions us. Checked against the
    // rendered text, not the raw HTML, so a name inside a link's address
    // doesn't count. PMs already stand out (and are always to us).
    val mentionsMe = remember(rendered.text, mentionRegex, msg.username, msg.isPm) {
        mentionRegex != null && !msg.isPm &&
            mentionRegex.matchEntire(msg.username) == null &&
            mentionRegex.containsMatchIn(rendered.text.text)
    }
    // A PM we sent comes back from the server with us as the sender and
    // `to` set; the other person in the conversation is who a reply goes to.
    val isOutgoingPm = msg.isPm && localName != null && msg.username.equals(localName, ignoreCase = true)
    val pmOtherParty = if (isOutgoingPm) msg.to ?: msg.username else msg.username
    val highlight = when {
        msg.isPm -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
        mentionsMe -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        else -> null
    }
    // A moderator's drink call (/d): its kind, as the server marks it.
    val isDrinkCall = msg.addClass == "drink"
    // How the rest are drawn (a /me, a shout; see kindLookOf), and if it's as
    // well how their name and time are (a shout's).
    val kindLook = remember(emotes.effects, msg.addClass, overVideo) { ChatHtml.kindLookOf(emotes.effects, msg.addClass, overVideo) }
    val nameLook = kindLook?.takeIf { msg.nameAsKind }
    val pmColor = MaterialTheme.colorScheme.tertiary
    val drawnName = remember(msg.isPm, nameColor, kindLook, pmColor) {
        if (msg.isPm) SpanStyle(color = pmColor) else nameStyleOf(msg, nameColor, kindLook)
    }
    val rowModifier = when {
        // Over video: no band behind it. A slim bar in the sender's colour
        // down its outer edge instead, which the text lines up against; a
        // PM's or a mention's wider, in its own colour.
        overVideo -> {
            val barColor = when {
                msg.isPm -> pmColor
                mentionsMe -> MaterialTheme.colorScheme.primary
                isDrinkCall -> DRINK_COLOR
                else -> drawnName.background.takeOrElse {
                    nameLook?.takeIf { msg.modFlair == null }?.let(ChatHtml::colorOf) ?: nameColor
                }
            }
            val barWidth = if (msg.isPm || mentionsMe || isDrinkCall) HIGHLIGHT_BAR_WIDTH else SENDER_BAR_WIDTH
            // A mention also has a blue wash from that edge, glowing brighter
            // for a moment as it comes in.
            val glow = if (mentionsMe) rememberMentionGlow(msg) else null
            modifier.fillMaxWidth()
                .drawBehind {
                    val w = barWidth.toPx()
                    // Drawn where it is on screen: the end's the left in a
                    // right-to-left language.
                    val onRightEdge = overVideoAtEnd == (layoutDirection == LayoutDirection.Ltr)
                    if (glow != null) {
                        val wash = MENTION_WASH.copy(alpha = MENTION_WASH_ALPHA + MENTION_GLOW_ALPHA * glow.value)
                        drawRect(
                            if (onRightEdge) {
                                Brush.horizontalGradient(0.1f to Color.Transparent, 1f to wash)
                            } else {
                                Brush.horizontalGradient(0f to wash, 0.9f to Color.Transparent)
                            }
                        )
                    }
                    val x = if (onRightEdge) size.width - w / 2 else w / 2
                    drawLine(barColor, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = w)
                }
                .padding(
                    start = if (overVideoAtEnd) 0.dp else barWidth + 8.dp,
                    end = if (overVideoAtEnd) barWidth + 8.dp else 0.dp
                )
        }
        highlight != null -> modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(highlight)
            .padding(horizontal = 8.dp, vertical = 4.dp)
        // A drink call boxed in, as on the website.
        isDrinkCall -> modifier.fillMaxWidth()
            .border(2.dp, DRINK_COLOR, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
        else -> modifier.fillMaxWidth()
    }

    // The name and time on a line above the message; the same person's
    // next messages go under it with neither, like Discord. Over video, the
    // name starts the message itself instead (namePrefix), and a /me's does
    // everywhere, being part of what it says.
    val nameStyle = MaterialTheme.typography.labelLarge
    val timeStyle = MaterialTheme.typography.labelSmall
    val timeColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val shownName = if (isOutgoingPm) "You → ${msg.to ?: "?"}" else msg.username
    val flairBackground = MaterialTheme.colorScheme.background
    val namePrefix = remember(continuesGroup, shownName, drawnName, msg.isPm, overVideo, flair, emotes.effects, kindLook) {
        when {
            msg.action -> actionName(msg, emotes.effects)
            overVideo && !continuesGroup -> {
                // A gradient the channel has for all of a message goes on
                // through the name, as on the page: a name there has a colour
                // of its own only with a moderator's hat on, on a label, or
                // from the channel. (A shadow-muted message has none: it's
                // all grey.)
                val inGradient = !msg.shadow && msg.modFlair == null && msg.adminLabel == null &&
                    (flair?.messageLook?.gradient ?: kindLook?.gradient) != null
                val style = if (inGradient) drawnName.copy(color = Color.Unspecified) else drawnName
                chatNamePrefix(shownName, msg.isPm, style.color, flair, flairBackground, style)
            }
            else -> null
        }
    }
    val flairInline = rememberFlairInline(if (continuesGroup || msg.action) null else flair)
    // A name whose colour or glow the channel animates (see appendNameWithFlair).
    val nameFx = remember(flair) { flair?.look?.takeIf { it.animatesColor && !msg.action }?.let { listOf(it) } ?: emptyList() }
    val header = remember(continuesGroup, shownName, drawnName, msg.timestamp, msg.isPm, overVideo, flair, nameLook) {
        if (continuesGroup || overVideo || msg.action) {
            null
        } else {
            buildAnnotatedString {
                // A shout's line is in its size and colours already.
                val onLabel = drawnName.background.isSpecified
                withStyle((if (nameLook == null) nameStyle.toSpanStyle() else SpanStyle()).merge(drawnName)) {
                    if (onLabel) append("\u00A0")
                    appendNameWithFlair(flair?.replacement ?: shownName, flair, drawnName.background.takeOrElse { flairBackground })
                    if (onLabel) append("\u00A0")
                }
                append("  ")
                withStyle(timeStyle.toSpanStyle().copy(color = if (nameLook == null) timeColor else Color.Unspecified)) {
                    append(formatTime(msg.timestamp))
                    if (msg.isPm) {
                        append("  ")
                        withStyle(SpanStyle(color = pmColor)) { append("PM") }
                    }
                }
            }
        }
    }
    // With its moving text in boxes, where some moves (see inlineMotions).
    val text = rendered.movingText ?: rendered.text
    val onNameClick = {
        // On a PM, tapping the name replies privately, not by dropping
        // "name: " into PUBLIC chat where the answer would be posted for the
        // whole channel to see.
        if (msg.isPm && onPmReply != null) onPmReply(pmOtherParty)
        else onUsernameClick(msg.username)
    }

    Column(rowModifier, horizontalAlignment = if (overVideo && overVideoAtEnd) Alignment.End else Alignment.Start) {
        if (header != null) {
            // Only the name line is clickable, not the row. The padding comes
            // after clickable so it grows the tap target: short names were
            // easy to miss otherwise.
            Text(
                if (nameFx.isEmpty()) header else animatedChatText(header, nameFx, animateText),
                inlineContent = flairInline,
                style = MaterialTheme.typography.bodyMedium.let { if (nameLook == null) it else ChatHtml.styleOf(nameLook, it) },
                modifier = Modifier
                    .then(if (usernameClickable) Modifier.clickable(onClick = onNameClick) else Modifier)
                    // Vertical only, so the name lines up with the message.
                    .padding(vertical = 4.dp)
            )
        }
        // ClickableText cannot take inlineContent, and inline emotes are not
        // negotiable, so the tap is hit-tested against the laid-out text
        // instead. Taps that don't land on a link fall through untouched.
        var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
        // Coloured for now where the channel's text changes colour; taps are
        // matched against [hit], whose places are the same. Over video, both
        // start with the name; so do a /me's anywhere, whose time comes after
        // it, as it has no name line for that.
        val animated = animatedChatText(text, rendered.textFx, animateText)
        val prefixShown = namePrefix?.let { if (nameFx.isEmpty()) it else animatedChatText(it, nameFx, animateText) }
        val timeAfter = if (!msg.action || continuesGroup || overVideo) null else remember(msg.timestamp, timeStyle, timeColor, kindLook) {
            buildAnnotatedString {
                // (After Hebrew or Arabic, digits would go before it.)
                append("$LEFT_TO_RIGHT  ")
                withStyle(timeStyle.toSpanStyle().merge(colorIn(kindLook, timeColor)).copy(fontStyle = FontStyle.Normal)) { append(formatTime(msg.timestamp)) }
            }
        }
        val shown = if (prefixShown == null) animated else remember(prefixShown, animated, timeAfter) {
            (prefixShown + animated).let { if (timeAfter == null) it else it + timeAfter }
        }
        val hit = if (namePrefix == null) text else remember(namePrefix, text) { namePrefix + text }
        // The channel's look for this person's messages, if it has one
        // (its own colours in the text still win, as on the page).
        // and for its kind (a /me action, a shout), which is on the
        // text itself on the page, so over this person's.
        val bodyStyle = aligned(MaterialTheme.typography.bodyMedium).let { base ->
            flair?.messageLook?.let { ChatHtml.styleOf(it, base) } ?: base
        }.let { base ->
            kindLook?.let { ChatHtml.styleOf(it, base) } ?: base
        }.let { base ->
            // A shadow-muted person's, which only moderators see: struck
            // through and grey, as the website shows its shadow chat.
            if (msg.shadow) {
                base.copy(
                    textDecoration = TextDecoration.LineThrough,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            } else base
        }
        val rowInline = if (namePrefix != null && flairInline.isNotEmpty()) inline + flairInline else inline
        // Text the channel's CSS moves is a box no wider than the row (see
        // inlineMotions): measured only in a row that has some.
        WithRowWidth(rendered.motions.isNotEmpty()) { rowWidthPx ->
            ChatText(
                text = shown,
                inlineContent = if (rowWidthPx == null) rowInline else rowInline + inlineMotions(rendered.motions, bodyStyle, inline, rendered.textFx, rowWidthPx, animateText, overVideo),
                overVideo = overVideo,
                style = bodyStyle,
                onTextLayout = { layout = it },
                modifier = Modifier
                    .pointerInput(hit, usernameClickable) {
                        // Emotes render small (28sp inline, still only 56sp even for
                        // a solo emote), and getOffsetForPosition only ever resolves
                        // to the exact character the finger landed on — a tap a few
                        // px off the actual glyph missed the emote's own char index
                        // entirely and fell through as "no emote", which is exactly
                        // the "requires excessive precision" complaint. This adds a
                        // forgiving margin around each emote's own rendered box
                        // before giving up on it, the same way a real touch target
                        // is bigger than its visible icon.
                        val tolerancePx = 10.dp.toPx()
                        detectTapGestures { pos ->
                            val l = layout ?: return@detectTapGestures
                            val offset = l.getOffsetForPosition(pos)
                            // The name at its start (over video, and a /me's
                            // anywhere): as a tap on the name line is.
                            if (usernameClickable && hit.getStringAnnotations(CHAT_NAME_TAG, offset, offset).isNotEmpty()) {
                                onNameClick()
                                return@detectTapGestures
                            }
                            // Emotes and links never overlap, but check emotes first
                            // since that's the more specific hit.
                            val emote = ChatHtml.emoteAt(hit, offset) ?: run {
                                val spans = hit.getStringAnnotations(
                                    ChatHtml.EMOTE_TAG, 0, hit.length
                                )
                                spans.firstOrNull { span ->
                                    val box = l.getBoundingBox(span.start)
                                    pos.x in (box.left - tolerancePx)..(box.right + tolerancePx) &&
                                        pos.y in (box.top - tolerancePx)..(box.bottom + tolerancePx)
                                }?.item
                            }
                            // A tap on a hidden spoiler only ever reveals it (the
                            // links and emotes inside aren't drawn as such until
                            // then — see ChatHtml.spoiler). Once revealed, a link or
                            // emote in it works like anywhere else, and a tap on its
                            // plain text hides it again. Skipped outright when
                            // revealSpoilers is on (TV): nothing is hidden there.
                            val spoilers = if (!revealSpoilers) ChatHtml.spoilersAt(hit, offset) else emptyList()
                            val hidden = spoilers.firstOrNull { it !in revealedSpoilers }
                            val link = if (overVideo) null else ChatHtml.linkAt(hit, offset)
                            when {
                                hidden != null -> revealedSpoilers = revealedSpoilers + hidden
                                emote != null -> onEmoteClick(emote)
                                link != null -> onLinkClick(link)
                                spoilers.isNotEmpty() -> revealedSpoilers = revealedSpoilers - spoilers.last()
                            }
                        }
                    }
            )
        }
    }
}

@Composable
fun PlaylistPanel(
    items: ImmutableList<PlaylistItem>,
    currentUid: Int,
    /** May start an item for everyone (ChannelUiState.canJump). */
    canJump: Boolean,
    /** May remove items (ChannelUiState.canDelete). */
    canDelete: Boolean,
    onJumpTo: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Mirrors the "stay in sync" setting (Prefs.syncEnabled). True is the
     *  ordinary channel-wide behavior below, unchanged. False is what
     *  unlocks personal picking instead — see [onPersonalPick]'s own doc
     *  comment for why it takes over the tap gesture entirely, even for a
     *  moderator who could otherwise jumpTo. */
    syncEnabled: Boolean = true,
    /** The uid personal picking has loaded right now (see
     *  ChannelViewModel.pickPersonal) — independent of [currentUid], which
     *  keeps tracking the channel's own real current item the whole time a
     *  personal pick is active, so switching sync back on can snap straight
     *  back to it. -1 while nothing is personally picked. */
    personalPickUid: Int = -1,
    /** Fires instead of [onJumpTo] when the user taps a row while sync is
     *  off. jumpTo is a moderator action that changes the item for
     *  EVERYONE on the channel — the whole point of turning sync off is to
     *  browse without affecting anyone else, so while it's off a tap always
     *  means "just for me", even for a moderator who could otherwise
     *  jumpTo. Never called for a row [MediaTypes.canResolveIndependently]
     *  rejects (see the disabled/greyed treatment below) — those items only
     *  ever get real playable data (direct sources, an embed URL) when
     *  they're the channel's actual current item, which a personal pick by
     *  definition isn't. */
    onPersonalPick: (PlaylistItem) -> Unit = {},
    /** Phone only: a small Sync switch by the search box, turning the
     *  channel's sync (Settings' "stay in sync") off to pick a video of your
     *  own, and back on to rejoin the channel. Null for none. */
    onSyncChange: ((Boolean) -> Unit)? = null,
    /** Show the "add a video" box — see ChannelUiState.canQueue. */
    canAdd: Boolean = false,
    /** Also offer "Play next" — see ChannelUiState.canQueueNext. */
    canAddNext: Boolean = false,
    queueStatus: QueueStatus? = null,
    /** (link, playNext) -> whether it was sent; false keeps the text so it can be fixed. */
    onAddLink: (String, Boolean) -> Boolean = { _, _ -> false },
    /** What we may do to the playlist as a moderator (see ModPowers). */
    mod: ModPowers = ModPowers.NONE,
    /** See ChannelUiState.playlistLocked. */
    locked: Boolean = true,
    onEdit: (PlaylistAction) -> Unit = {}
) {
    if (items.isEmpty() && !canAdd) {
        EmptyPanel("The playlist is empty, or you do not have permission to see it.", modifier)
        return
    }

    // Phone counterpart to TvPlaylistView's own search field — same
    // title-substring filter, just without the D-pad focus plumbing that
    // view needs and this one, being touch-driven, doesn't.
    var query by remember { mutableStateOf("") }
    val filtered = remember(items, query) {
        if (query.isBlank()) items
        else items.filter { it.title.contains(query, ignoreCase = true) }
    }
    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.primary

    Column(modifier.fillMaxSize()) {
        if (canAdd) {
            AddVideoBox(canAddNext = canAddNext, status = queueStatus, onAddLink = onAddLink)
        }
        if (items.isEmpty()) {
            EmptyPanel("The playlist is empty.", Modifier.weight(1f))
            return@Column
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search playlist") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f)
            )
            if (onSyncChange != null) {
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = syncEnabled,
                    onClick = { onSyncChange(!syncEnabled) },
                    label = { Text(if (syncEnabled) "Sync" else "Sync off") },
                    leadingIcon = {
                        Icon(
                            if (syncEnabled) Icons.Default.Sync else Icons.Default.SyncDisabled,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    },
                    // Off, it's in the amber of the glow under the video
                    // (see drawSyncOffGlow), so the two read as the same
                    // thing. On, as it always was.
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SyncOffAmber.copy(alpha = 0.12f),
                        labelColor = SyncOffAmber,
                        iconColor = SyncOffAmber
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = syncEnabled,
                        borderColor = SyncOffAmber.copy(alpha = 0.6f)
                    )
                )
            }
            PlaylistModMenu(mod, locked, onEdit)
        }

        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "No matches for \"$query\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                // uid is already unique and stable once assigned — appending idx
                // on top of it defeated Compose's recomposition-avoidance, since
                // any playlist mutation shifts every downstream idx and so
                // changes every key below it, forcing a full rebuild instead of
                // reusing existing item composition state. uid < 0 (no id yet)
                // is the one case idx is still needed for.
                itemsIndexed(filtered, key = { idx, item -> if (item.uid >= 0) "item_${item.uid}" else "pos_${idx}_${item.mediaId}" }) { _, item ->
                    val personallyResolvable = MediaTypes.canResolveIndependently(item.type)
                    val isCurrent = if (syncEnabled) item.uid == currentUid else item.uid == personalPickUid
                    val rowEnabled = if (syncEnabled) canJump else personallyResolvable
                    Row(
                        Modifier.fillMaxWidth()
                            .background(
                                if (isCurrent) MaterialTheme.colorScheme.surfaceContainerHigh
                                else Color.Transparent
                            )
                            // Greyed out, not hidden or error-on-tap — items that
                            // can't be resolved from playlist data alone (custom
                            // embeds like an 8chan/kinoplex stream, any "direct
                            // source" item) simply aren't tappable while sync is
                            // off, same as a row a non-moderator can't jumpTo today.
                            .alpha(if (rowEnabled) 1f else 0.4f)
                            .clickable(enabled = rowEnabled) {
                                if (syncEnabled) onJumpTo(item.uid) else onPersonalPick(item)
                            }
                            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCurrent) {
                            Icon(
                                Icons.Default.PlayArrow, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                buildAnnotatedString {
                                    append(item.duration)
                                    append(" · ")
                                    // Where it's from, as a link to its page (as the
                                    // website links its playlist titles): a tap on it
                                    // opens that in the browser; anywhere else on the
                                    // row does what it always did.
                                    val link = item.link
                                    if (link == null) append(MediaTypes.label(item.type))
                                    else withLink(
                                        LinkAnnotation.Url(link, TextLinkStyles(SpanStyle(color = linkColor))) {
                                            openInBrowser(context, link)
                                        }
                                    ) { append(MediaTypes.label(item.type) + " ↗") }
                                    if (item.queueby.isNotBlank()) { append(" · "); append(item.queueby) }
                                    if (item.temp) append(" · temporary")
                                    if (!syncEnabled && !personallyResolvable) { append(" · unavailable unsynced") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ItemModMenu(item, items, currentUid, mod, onEdit)
                        if (canDelete) {
                            IconButton(onClick = { onDelete(item.uid) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Paste a link, add it to the channel's playlist — the same thing as the
 * website's "add from URL" box. Only shown when the channel's permissions
 * allow it (see ChannelUiState.canQueue); ChannelViewModel.queueLink turns
 * the link into CyTube's (type, id) and reports back through [status].
 */
@Composable
private fun AddVideoBox(
    canAddNext: Boolean,
    status: QueueStatus?,
    onAddLink: (String, Boolean) -> Boolean
) {
    var link by remember { mutableStateOf("") }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val busy = status?.inProgress == true
    val canSubmit = link.isNotBlank() && !busy
    fun submit(playNext: Boolean) {
        if (canSubmit && onAddLink(link, playNext)) link = ""
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedTextField(
            value = link,
            onValueChange = { link = it },
            singleLine = true,
            placeholder = { Text("Paste a video link to add") },
            // One tap instead of long-press → Paste. Whatever the share
            // sheet copied (title and all) is fine: the link is picked out
            // of it when adding (MediaLink.extractLink).
            trailingIcon = {
                IconButton(onClick = {
                    scope.launch {
                        val clip = clipboard.getClipEntry()?.clipData ?: return@launch
                        if (clip.itemCount > 0) clip.getItemAt(0).text?.let { link = it.toString().trim() }
                    }
                }) {
                    Icon(Icons.Default.ContentPaste, contentDescription = "Paste link")
                }
            },
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit(playNext = false) }),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (status != null) {
                Text(
                    status.message,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (status.isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            if (canAddNext) {
                OutlinedButton(onClick = { submit(playNext = true) }, enabled = canSubmit) {
                    Text("Play next")
                }
            }
            Button(onClick = { submit(playNext = false) }, enabled = canSubmit) {
                Text("Add")
            }
        }
    }
    HorizontalDivider()
}

/**
 * Voting only — creating or closing a poll is a moderator action done from
 * the site itself. counts entries of -1 mean the owner obscured the poll
 * (see [Poll.isObscured]); those show "?" and no bar instead of a fake 0.
 */
@Composable
fun PollPanel(
    poll: Poll?,
    myVote: Int?,
    onVote: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** See ChannelUiState.canVotePoll. */
    canVote: Boolean = true,
    /** Clears a closed poll. */
    onDismiss: () -> Unit = {},
    /** The channel's emotes, shown in the poll as its page's script shows
     *  them, when emotes are shown at all. */
    emotes: EmoteSet = EmoteSet.EMPTY,
    showEmotes: Boolean = true,
    /** May open and close polls (ModPowers.polls). */
    canControl: Boolean = false,
    onEndPoll: () -> Unit = {},
    /** Opens a poll, then hears what went wrong (null once it's open). */
    onOpenPoll: (NewPoll, (String?) -> Unit) -> Unit = { _, done -> done(null) }
) {
    var newPoll by remember { mutableStateOf(false) }
    if (newPoll) NewPollDialog(onOpen = onOpenPoll, onDismiss = { newPoll = false })
    if (poll == null) {
        if (!canControl) {
            EmptyPanel("No poll is running right now.", modifier)
        } else {
            Column(
                modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("No poll is running right now.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { newPoll = true }) { Text("New poll") }
            }
        }
        return
    }
    val votingOpen = !poll.closed && canVote

    // Scrolls: a poll can have more options than there's room for, and the
    // last ones were off the bottom, where they couldn't be voted for.
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PollRichText(poll.title, MaterialTheme.typography.titleMedium, Modifier.weight(1f), emotes, showEmotes)
            if (canControl && !poll.closed) {
                TextButton(onClick = onEndPoll) { Text("End poll", color = MaterialTheme.colorScheme.error) }
            }
            if (canControl && poll.closed) {
                TextButton(onClick = { newPoll = true }) { Text("New poll") }
            }
            if (poll.closed) {
                TextButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            buildString {
                if (poll.closed) append("Poll closed · opened by ") else append("Opened by ")
                append(poll.initiator.ifBlank { "the channel" })
                if (poll.isObscured) append(" · results hidden until it closes")
                else {
                    append(" · ")
                    append(poll.totalVotes)
                    append(if (poll.totalVotes == 1) " vote" else " votes")
                    if (poll.hiddenFromOthers && !poll.closed) append(" · hidden from non-moderators")
                }
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!poll.closed && !canVote) {
            Spacer(Modifier.height(4.dp))
            Text(
                "This channel doesn't allow you to vote in polls.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(Modifier.height(16.dp))

        poll.options.forEachIndexed { i, option ->
            val count = poll.counts.getOrElse(i) { -1 }
            val fraction = if (poll.totalVotes > 0 && count >= 0) count.toFloat() / poll.totalVotes else 0f
            val selected = myVote == i

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .clickable(enabled = votingOpen) { onVote(i) }
                    .padding(12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    PollRichText(option, MaterialTheme.typography.bodyMedium, Modifier.weight(1f), emotes, showEmotes)
                    Text(
                        if (count < 0) "?" else count.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!poll.isObscured) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { fraction.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}

/**
 * A poll title or option: any `[img](url)` shown as the picture (only here;
 * the chat notice shows it as a link), the channel's emotes shown as in chat
 * (poll text is plain text, emote codes and all: the website's own script
 * turns them into emotes), and plain links made tappable. Tapping a link
 * opens it; tapping anywhere else on an option still votes.
 */
@Composable
private fun PollRichText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    emotes: EmoteSet = EmoteSet.EMPTY,
    showEmotes: Boolean = true
) {
    val context = LocalContext.current
    val linkColor = MaterialTheme.colorScheme.primary
    val images = remember(text) { imageTagUrls(text) }
    val remaining = remember(text) { removeImageTags(text) }
    val rendered = remember(remaining, showEmotes, emotes) {
        ChatHtml.render(htmlEscaped(remaining), greentext = false, linkColor = Color.Unspecified, showImages = showEmotes, emotes = emotes)
    }
    val annotated = remember(rendered, linkColor) {
        buildAnnotatedString {
            append(rendered.text)
            for (link in rendered.text.getStringAnnotations(ChatHtml.LINK_TAG, 0, rendered.text.length)) {
                addLink(
                    LinkAnnotation.Url(
                        link.item,
                        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                    ) { openInBrowser(context, link.item) },
                    link.start,
                    link.end
                )
            }
        }
    }
    val inline = inlineEmotes(
        rendered.imageUrls,
        if (rendered.soloEmoteCount > 0) SOLO_EMOTE_HEIGHT else EMOTE_HEIGHT,
        rendered.fx
    )
    Column(modifier) {
        images.forEach { url ->
            PollPicture(url, linkColor)
            Spacer(Modifier.height(6.dp))
        }
        if (annotated.isNotEmpty()) {
            Text(animatedChatText(annotated, rendered.textFx), style = style, inlineContent = inline)
        }
    }
}

/**
 * A poll's picture, asked for as chat asks for any picture (resolveMediaUrl:
 * an http one over https, as a browser does on CyTube's https page). One that
 * doesn't load (gone, not a picture, a host that turns the app away) shows
 * its address, to open, instead of an empty space.
 */
@Composable
private fun PollPicture(url: String, linkColor: Color) {
    val context = LocalContext.current
    var failed by remember(url) { mutableStateOf(false) }
    if (failed) {
        val link = remember(url, linkColor) {
            buildAnnotatedString {
                append(url)
                addLink(
                    LinkAnnotation.Url(
                        url,
                        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                    ) { openInBrowser(context, url) },
                    0,
                    url.length
                )
            }
        }
        Text(link, style = MaterialTheme.typography.bodyMedium)
    } else {
        AsyncImage(
            model = resolveMediaUrl(url),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).clip(RoundedCornerShape(8.dp)),
            onError = { failed = true }
        )
    }
}

/** [text] as HTML text: its markup characters escaped. */
private fun htmlEscaped(text: String): String = text
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

@Composable
fun UsersPanel(
    users: ImmutableList<ChannelUser>,
    modifier: Modifier = Modifier,
    /** Our own name, so we don't offer to PM ourselves. */
    localName: String? = null,
    /** Start a private message to that user; null hides the option. */
    onStartPm: ((String) -> Unit)? = null,
    /** Ignored names, lowercased (see isIgnoredName): shown crossed out. */
    ignored: ImmutableSet<String> = persistentSetOf(),
    /** Ignore that user, or stop ignoring them; null hides the option. */
    onToggleIgnore: ((String) -> Unit)? = null,
    /** The channel's own name colours, from its CSS (see ChannelStyle). */
    nameColors: NameColors = NameColors.NONE,
    /** A colour filter the channel's CSS puts over its user list, as a 4x5
     *  colour matrix (see ChatFilters); null for none. */
    colorFilter: List<Float>? = null,
    /** What the channel's CSS adds to people's names here, and how it draws
     *  them (.userlist-Name: see NameFlair). */
    userListFlairs: NameFlairs = NameFlairs.NONE,
    /** What we may do to people here as a moderator (see ModPowers), our
     *  rank and who leads; [onModerate] does it, null for no tools. */
    mod: ModPowers = ModPowers.NONE,
    myRank: Double = 0.0,
    leader: String? = null,
    onModerate: ((PersonAction) -> Unit)? = null
) {
    // Asked here, not in a row: a row goes when its person leaves, and the
    // window with it (see PersonAskDialog).
    var ask by remember { mutableStateOf<PersonAsk?>(null) }
    if (onModerate != null) {
        ask?.let { PersonAskDialog(it, myRank, onModerate, onDismiss = { ask = null }) }
    }
    if (users.isEmpty()) {
        EmptyPanel("No users listed.", modifier)
        return
    }
    val sorted = remember(users) {
        users.distinctBy { it.name }.sortedWith(compareByDescending<ChannelUser> { it.rank }.thenBy { it.name.lowercase() })
    }

    LazyColumn(modifier.fillMaxSize().colorMatrixLayer(colorFilter), contentPadding = PaddingValues(vertical = 8.dp)) {
        items(sorted, key = { it.name }) { user ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape)
                        .background(
                            if (user.afk) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.primary
                        )
                )
                val background = MaterialTheme.colorScheme.background
                // As the website's user list: every rank CyTube colours in
                // its colour (the channel's, else cytu.be's own), and the
                // channel's colour for everyone else, if it has one.
                val channelColor = remember(user.rank, nameColors, background) {
                    (nameColors.websiteColor(user.rank) ?: nameColors.everyone)
                        ?.let { readableOn(Color(it), background) }
                }
                val isMe = user.name.equals(localName, ignoreCase = true)
                // Never ourselves, even if our name is on the list from before.
                val isIgnored = !isMe && isIgnoredName(user.name, ignored)
                val nameColor = when {
                    channelColor != null && user.afk -> channelColor.copy(alpha = 0.5f)
                    channelColor != null -> channelColor
                    user.afk -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                }
                // Owners, admins and site admins in bold, as CyTube has them.
                val nameStyle = MaterialTheme.typography.bodyMedium.let {
                    if (NameColors.rankClass(user.rank).let { c -> c == NameColors.OWNER || c == NameColors.SITE_ADMIN }) {
                        it.copy(fontWeight = FontWeight.Bold)
                    } else it
                }
                // As the channel draws this person here, with what it adds
                // (a title after the name, say); not while ignored, which
                // is drawn as ever.
                val listFlair = remember(user.name, userListFlairs, isIgnored) {
                    if (isIgnored) null else userListFlairs.forName(user.name)
                }
                val listInline = rememberFlairInline(listFlair, heightSp = 14f)
                val look = listFlair?.look
                val shownName = remember(user.name, listFlair, background) {
                    buildAnnotatedString {
                        if (listFlair != null && listFlair.before.isNotEmpty()) {
                            withStyle(SpanStyle(fontSize = 0.85.em)) { appendFlair(listFlair.before, 'b', background) }
                            append(" ")
                        }
                        if (look != null) withStyle(ChatHtml.styleOf(look)) { append(user.name) } else append(user.name)
                        if (listFlair != null && listFlair.after.isNotEmpty()) {
                            append(" ")
                            withStyle(SpanStyle(fontSize = 0.85.em)) { appendFlair(listFlair.after, 'a', background) }
                        }
                    }
                }
                // An away name drawn in the channel's colour fades as a whole.
                val fadeAway = user.afk && look != null
                Text(
                    shownName,
                    inlineContent = listInline,
                    // Crossed out, as the website shows someone ignored.
                    style = if (isIgnored) {
                        nameStyle.copy(textDecoration = TextDecoration.LineThrough)
                    } else nameStyle,
                    color = when {
                        isIgnored -> nameColor.copy(alpha = nameColor.alpha * 0.5f)
                        fadeAway -> nameColor.copy(alpha = 1f)
                        else -> nameColor
                    },
                    modifier = Modifier.weight(1f).then(if (fadeAway) Modifier.alpha(0.5f) else Modifier)
                )
                rankLabel(user.rank)?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // Muted (or shadow muted), for whoever can lift it.
                if (user.muted && mod.mute) {
                    Text("muted", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error)
                }
                if (onModerate != null) {
                    PersonModButton(user, isMe, mod, myRank, leader, onModerate, onAsk = { ask = it })
                }
                if (onToggleIgnore != null && !isMe) {
                    IconButton(onClick = { onToggleIgnore(user.name) }) {
                        Icon(
                            Icons.Default.Block,
                            contentDescription = if (isIgnored) "Stop ignoring ${user.name}" else "Ignore ${user.name}",
                            tint = if (isIgnored) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (onStartPm != null && !isMe) {
                    IconButton(onClick = { onStartPm(user.name) }) {
                        Icon(
                            Icons.Default.MailOutline,
                            contentDescription = "Private message ${user.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * [color] lightened just enough to read on [background] (3:1 contrast): a
 * channel picks its colours for its own page, and a deep purple that works
 * there can all but vanish on the app's dark grey.
 */
internal fun readableOn(color: Color, background: Color): Color {
    fun contrast(c: Color): Float {
        val a = c.luminance(); val b = background.luminance()
        return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
    }
    var c = color
    var step = 0
    while (contrast(c) < 3f && step < 10) {
        c = lerp(c, Color.White, 0.15f)
        step++
    }
    return c
}

/** Rank thresholds follow src/user.js / Rank flags in the CyTube source. */
private fun rankLabel(rank: Double): String? = when {
    rank >= 255 -> "Site Admin"
    rank >= 4 -> "Owner"
    rank >= 3 -> "Admin"
    rank >= 2 -> "Moderator"
    else -> null
}

@Composable
private fun EmptyPanel(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
