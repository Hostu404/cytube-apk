package com.cytube.mobile.ui.channel

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.IntOffset
import com.cytube.mobile.net.EmoteFrame
import com.cytube.mobile.net.EmoteStyle
import com.cytube.mobile.net.TextLook
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * An emote drawn with one of the channel's modifiers (ChatHtml.EmoteFx):
 * the emote the modifier acts on, and for a stacking modifier ("/overlay
 * pepe hat") the second emote drawn over it, both centred in the space the
 * line of text keeps for them. [heightPx] is an ordinary emote's height,
 * which the channel's CSS px values are scaled to.
 */
@Composable
internal fun FxEmote(fx: ChatHtml.EmoteFx, heightPx: Int, onAspect: (String, Float) -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        StyledEmote(fx.urls[0], fx.modifier.target, fx.baseEmotePx, heightPx, onAspect)
        fx.urls.getOrNull(1)?.let { StyledEmote(it, fx.modifier.top, fx.baseEmotePx, heightPx, onAspect) }
    }
}

@Composable
private fun StyledEmote(
    url: String,
    style: EmoteStyle,
    baseEmotePx: Float,
    heightPx: Int,
    onAspect: (String, Float) -> Unit
) {
    // The same shared copy as a plain emote's (see SharedEmotes).
    val painter = rememberSharedEmotePainter(url, heightPx) { shape, _ -> onAspect(url, shape) }
    val pxScale = heightPx / baseEmotePx.coerceAtLeast(1f)

    // When it first appeared, kept while it's scrolled off and back (a
    // one-off animation such as "/shrink" doesn't replay), and a clock that
    // ticks only while something is moving. The clock is read only while
    // drawing, so each tick redraws this emote alone, and it ticks at most
    // 30 times a second (MIN_TICK_MS): smooth enough for these effects, and
    // half the redrawing of following the screen's own 60+ a second, which
    // matters with a chat full of them beside a playing video.
    val startedAt = rememberSaveable { SystemClock.uptimeMillis() }
    val now = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val anim = style.animation
    // Held still (no ticks) while LocalEmotesStill, like a GIF (see SharedEmotes).
    val holdStill = LocalEmotesStill.current
    if (anim != null) {
        LaunchedEffect(anim, holdStill) {
            if (holdStill) return@LaunchedEffect
            val endsAt = anim.endsAtMs
            while (true) {
                // Asleep until the next tick, on a grid every emote shares so they
                // all move in the same frame; then a frame (none while off screen).
                delay((MIN_TICK_MS - SystemClock.uptimeMillis() % MIN_TICK_MS).milliseconds)
                withFrameMillis { }
                val t = SystemClock.uptimeMillis()
                now.longValue = t
                if (endsAt != null && t - startedAt > endsAt) break
            }
        }
    }
    val still: EmoteFrame? = remember(style, heightPx) {
        if (anim == null) style.frameAt(0L, heightPx.toFloat(), heightPx.toFloat(), pxScale) else null
    }
    fun frame(width: Float, height: Float): EmoteFrame =
        still ?: style.frameAt((now.longValue - startedAt).coerceAtLeast(0L), width, height, pxScale)

    val localDensity = LocalDensity.current
    // Blur and drop shadows need Android 12's render effects; on older
    // phones the emote is simply drawn without them.
    val effectsSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val blurPx = if (effectsSupported) still?.blurPx ?: 0f else 0f
    val shadow = if (effectsSupported) still?.shadow else null
    val shadowColor = LocalContentColor.current

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val f = frame(size.width, size.height)
                translationX = f.translationX
                translationY = f.translationY
                scaleX = f.scaleX
                scaleY = f.scaleY
                rotationZ = f.rotationZ
                rotationX = f.rotationX
                rotationY = f.rotationY
                alpha = f.alpha
                transformOrigin = TransformOrigin(style.originX, style.originY)
                cameraDistance = 12f * density
            }
    ) {
        if (shadow != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .offset { IntOffset(shadow[0].roundToInt(), shadow[1].roundToInt()) }
                    .then(
                        if (shadow[2] > 0f) {
                            Modifier.blur(with(localDensity) { (shadow[2] / 2f).toDp() }, BlurredEdgeTreatment.Unbounded)
                        } else Modifier
                    )
                    .drawBehind { drawFit(painter, ColorFilter.tint(shadowColor, BlendMode.SrcIn)) }
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (blurPx > 0f) Modifier.blur(with(localDensity) { blurPx.toDp() }, BlurredEdgeTreatment.Unbounded)
                    else Modifier
                )
                .drawBehind {
                    val matrix = frame(size.width, size.height).colorMatrix
                    drawFit(painter, matrix?.let { ColorFilter.colorMatrix(ColorMatrix(it)) })
                }
        )
    }
}

/**
 * A box of chat text the channel's CSS moves (see ChatHtml.MotionBox), in the
 * space its line keeps for it: its text laid out as it was measured for that
 * space (the row's [style], with [inline]'s emotes, no wider than
 * [rowWidthPx]) with [textFx]'s changing colours (while [animateColors], as
 * the row's own), and moved as the website moves it. Its offsets' percentages
 * are of the row's width, as the message's on the page; [pxScale] is one of
 * the channel's CSS px on screen. Timed as the emotes' effects are: by the
 * clock, not Android's animation settings, at most 30 times a second,
 * redrawing this box alone (never laying the row out again), and held still
 * while emotes are.
 */
@Composable
internal fun MovingText(
    box: ChatHtml.MotionBox,
    style: TextStyle,
    inline: Map<String, InlineTextContent>,
    textFx: List<TextLook>,
    rowWidthPx: Int,
    pxScale: Float,
    animateColors: Boolean
) {
    val motion = box.motion
    val startedAt = rememberSaveable { SystemClock.uptimeMillis() }
    val now = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val anim = motion.style.animation
    val holdStill = LocalEmotesStill.current
    if (anim != null) {
        LaunchedEffect(anim, holdStill) {
            if (holdStill) return@LaunchedEffect
            val endsAt = anim.endsAtMs
            while (true) {
                // On the emotes' shared grid (see StyledEmote).
                delay((MIN_TICK_MS - SystemClock.uptimeMillis() % MIN_TICK_MS).milliseconds)
                withFrameMillis { }
                val t = SystemClock.uptimeMillis()
                now.longValue = t
                if (endsAt != null && t - startedAt > endsAt) break
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val f = motion.frameAt((now.longValue - startedAt).coerceAtLeast(0L), size.width, size.height, pxScale, rowWidthPx.toFloat())
                translationX = f.translationX
                translationY = f.translationY
                scaleX = f.scaleX
                scaleY = f.scaleY
                rotationZ = f.rotationZ
                rotationX = f.rotationX
                rotationY = f.rotationY
                alpha = f.alpha
                transformOrigin = TransformOrigin(motion.style.originX, motion.style.originY)
                cameraDistance = 12f * density
            }
    ) {
        Text(
            animatedChatText(box.text, textFx, animateColors),
            style = style,
            inlineContent = inline,
            // Wrapped at the row's width, as it was measured (see
            // inlineMotions), so its lines break where its space expects.
            modifier = Modifier.layout { measurable, constraints ->
                val text = measurable.measure(Constraints(maxWidth = rowWidthPx.coerceAtLeast(1)))
                layout(constraints.maxWidth, constraints.maxHeight) { text.place(0, 0) }
            }
        )
    }
}

/** The shortest time between redraws of an animated emote: 30 a second. */
private const val MIN_TICK_MS = 33L

/** The shortest time between recolourings of text whose colour changes: 15
 *  a second, smooth enough for a colour cycle, and each is a fresh layout
 *  of its line, unlike an emote's redraw. */
private const val TEXT_TICK_MS = 66L

/**
 * [text] with its text whose colour changes over time (a channel's rainbow,
 * see ChatHtml.TEXT_FX_TAG) coloured for now, from [fx], readable. It ticks
 * at most 15 times a second while on screen and [animate] is on (a chat
 * only animates its newest messages: a screenful of rainbows recolouring at
 * once would cost the video its smoothness), only until every animation in
 * it has finished, and holds still while emotes do (LocalEmotesStill). Not
 * animating, it shows each one's first colour.
 */
@Composable
internal fun animatedChatText(text: AnnotatedString, fx: List<TextLook>, animate: Boolean = true): AnnotatedString {
    if (fx.isEmpty()) return text
    val ranges = remember(text) { text.getStringAnnotations(ChatHtml.TEXT_FX_TAG, 0, text.length) }
    val startedAt = rememberSaveable { SystemClock.uptimeMillis() }
    val now = remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    val holdStill = LocalEmotesStill.current || !animate
    LaunchedEffect(fx, holdStill) {
        if (holdStill) return@LaunchedEffect
        val endsAt = fx.map { it.animation?.endsAtMs }.let { ends -> if (null in ends) null else ends.filterNotNull().maxOrNull() }
        while (true) {
            // As the emotes': asleep until the next tick on a shared grid.
            delay((TEXT_TICK_MS - SystemClock.uptimeMillis() % TEXT_TICK_MS).milliseconds)
            withFrameMillis { }
            val t = SystemClock.uptimeMillis()
            now.longValue = t
            if (endsAt != null && t - startedAt > endsAt) break
        }
    }
    val elapsed = if (animate) (now.longValue - startedAt).coerceAtLeast(0L) else 0L
    return remember(text, fx, elapsed) {
        buildAnnotatedString {
            append(text)
            for (range in ranges) {
                val look = range.item.toIntOrNull()?.let { fx.getOrNull(it) } ?: continue
                // Its colour, its glow, or both, as they are now.
                val color = look.colorAt(elapsed)
                val shadow = look.shadowAt(elapsed)
                if (color == null && shadow == null) continue
                addStyle(
                    SpanStyle(
                        color = color?.let { Color(ChatHtml.readableColor(look, it)) } ?: Color.Unspecified,
                        shadow = shadow?.let(ChatHtml::shadowOf)
                    ),
                    range.start, range.end
                )
            }
        }
    }
}

/** Draws [painter] fitted and centred in this box, as ContentScale.Fit. */
private fun DrawScope.drawFit(painter: Painter, colorFilter: ColorFilter?) {
    val intrinsic = painter.intrinsicSize
    if (intrinsic.isUnspecified || intrinsic.width <= 0f || intrinsic.height <= 0f) {
        with(painter) { draw(size, colorFilter = colorFilter) }
        return
    }
    val scale = min(size.width / intrinsic.width, size.height / intrinsic.height)
    val w = intrinsic.width * scale
    val h = intrinsic.height * scale
    translate((size.width - w) / 2f, (size.height - h) / 2f) {
        with(painter) { draw(Size(w, h), colorFilter = colorFilter) }
    }
}
