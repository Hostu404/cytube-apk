package com.cytube.mobile.ui.channel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import coil.imageLoader
import coil.memory.MemoryCache
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * One copy of each emote picture on screen, at each size, shared by every
 * chat row, Niconico comment and emote effect that shows it.
 *
 * Coil keeps only still pictures in its memory cache, so every row showing a
 * GIF decoded its own copy, and each copy went on decoding frames in the
 * background as it played: twenty rows of one GIF were twenty animations.
 * Here the first to show a picture loads it, the rest draw that same copy,
 * and every copy of a GIF moves in step, as in a browser.
 *
 * A GIF's copy moves while anything showing it wants it moving. A chat row
 * with the lights down doesn't (LocalEmotesStill): it draws the GIF's still
 * first frame instead, never the moving copy, as Android moves a GIF in
 * every place it's drawn, so a Niconico comment can keep it moving over the
 * video meanwhile. That still frame is made when the GIF is first decoded and
 * kept in Coil's memory cache, so a row showing the GIF after every copy is
 * gone shows it at once, and it starts moving a decode later.
 *
 * A copy nothing shows any more is kept [graceMs] (scrolling back, the next
 * Niconico comment with it), at most [maxIdle] of them, then freed;
 * [trimIdle] frees them at once. Main thread only.
 */
internal class EmoteShare(
    /** Starts loading [Key]'s picture, calling back with it (null: it
     *  failed); returns what cancels it. */
    private val load: (Key, (Drawable?) -> Unit) -> () -> Unit,
    /** A still frame kept from before, if there is one. */
    private val stillOf: (Key) -> Bitmap?,
    /** Keeps the frame a moving picture shows now as its still frame. */
    private val makeStill: (Key, Drawable) -> Bitmap?,
    private val scheduler: Scheduler,
    private val graceMs: Long = 10_000,
    private val maxIdle: Int = 32
) {
    fun interface Scheduler {
        /** Runs [action] after [delayMs]; the returned function cancels it. */
        fun after(delayMs: Long, action: Runnable): () -> Unit
    }

    data class Key(val url: String, val heightPx: Int)

    /** One picture's copy, and what's showing it. */
    inner class Entry internal constructor(val key: Key) : Drawable.Callback {
        /** The picture once loaded; a GIF's is Animatable. */
        var drawable: Drawable? by mutableStateOf(null)
            internal set

        /** A moving picture's still frame, once made or found. */
        var still: Bitmap? by mutableStateOf(null)
            internal set

        /** Changed when the picture asks to be redrawn: whatever draws it
         *  reads this, so each one showing it is redrawn. */
        val frame = mutableIntStateOf(0)

        internal var users = 0
        internal var movers = 0
        internal var loading = false
        internal var cancelLoad: (() -> Unit)? = null
        internal var cancelFree: (() -> Unit)? = null
        private val scheduled = HashMap<Runnable, () -> Unit>()

        override fun invalidateDrawable(who: Drawable) {
            frame.intValue++
        }

        override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
            scheduled.remove(what)?.invoke()
            val delayMs = (`when` - SystemClock.uptimeMillis()).coerceAtLeast(0L)
            scheduled[what] = scheduler.after(delayMs) {
                scheduled.remove(what)
                what.run()
            }
        }

        override fun unscheduleDrawable(who: Drawable, what: Runnable) {
            scheduled.remove(what)?.invoke()
        }

        internal fun unscheduleAll() {
            scheduled.values.toList().forEach { it() }
            scheduled.clear()
        }
    }

    private val entries = HashMap<Key, Entry>()

    /** Entries nothing shows, oldest first. */
    private val idle = LinkedHashSet<Entry>()

    /** How many pictures have a copy, shown or kept. */
    val size: Int get() = entries.size

    /** [key]'s copy for one more thing showing it, [moving] or held still. */
    fun acquire(key: Key, moving: Boolean): Entry {
        val entry = entries.getOrPut(key) { Entry(key) }
        if (idle.remove(entry)) {
            entry.cancelFree?.invoke()
            entry.cancelFree = null
        }
        entry.users++
        if (moving) entry.movers++
        if (entry.still == null) entry.still = stillOf(key)
        if (entry.drawable == null && !entry.loading) startLoad(entry)
        run(entry)
        return entry
    }

    /** One thing showing [entry] now wants it [moving], or held still. */
    fun setMoving(entry: Entry, moving: Boolean) {
        if (entries[entry.key] !== entry) return
        entry.movers += if (moving) 1 else -1
        run(entry)
    }

    /** One thing showing [entry] is gone; it was [moving], or held still. */
    fun release(entry: Entry, moving: Boolean) {
        if (entries[entry.key] !== entry) return
        entry.users--
        if (moving) entry.movers--
        run(entry)
        if (entry.users == 0) {
            idle += entry
            entry.cancelFree = scheduler.after(graceMs) { free(entry) }
            while (idle.size > maxIdle) free(idle.first())
        }
    }

    /** Frees every copy nothing shows now. */
    fun trimIdle() {
        idle.toList().forEach(::free)
    }

    private fun startLoad(entry: Entry) {
        entry.loading = true
        val cancel = load(entry.key) { drawable -> loaded(entry, drawable) }
        // A picture already in memory arrives before load returns.
        if (entry.loading) entry.cancelLoad = cancel
    }

    private fun loaded(entry: Entry, drawable: Drawable?) {
        if (!entry.loading || entries[entry.key] !== entry) {
            (drawable as? Animatable)?.stop()
            return
        }
        entry.loading = false
        entry.cancelLoad = null
        // Failed: the next thing to show it tries again.
        if (drawable == null) return
        // Drawn at its own size, each place scaling it as it draws: Android
        // draws a moving picture at the one size it was last given wherever
        // it's drawn, so it's never resized for one of them.
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        if (width > 0 && height > 0) drawable.setBounds(0, 0, width, height)
        drawable.callback = entry
        if (drawable is Animatable) {
            // Not moving yet: its first frame.
            makeStill(entry.key, drawable)?.let { entry.still = it }
        }
        entry.drawable = drawable
        run(entry)
    }

    /** A moving picture's copy moves while anything showing it wants it moving. */
    private fun run(entry: Entry) {
        val animation = entry.drawable as? Animatable ?: return
        if (entry.movers > 0) {
            if (!animation.isRunning) animation.start()
        } else if (animation.isRunning) {
            animation.stop()
        }
    }

    private fun free(entry: Entry) {
        if (entries[entry.key] === entry) entries.remove(entry.key)
        idle -= entry
        entry.cancelFree?.invoke()
        entry.cancelFree = null
        if (entry.loading) {
            entry.loading = false
            entry.cancelLoad?.invoke()
            entry.cancelLoad = null
        }
        entry.drawable?.let { drawable ->
            (drawable as? Animatable)?.stop()
            drawable.callback = null
        }
        entry.unscheduleAll()
        entry.drawable = null
    }
}

/** The app's [EmoteShare], loading through Coil like any emote. */
internal object SharedEmotes {
    private var share: EmoteShare? = null
    private val main by lazy { Handler(Looper.getMainLooper()) }

    fun share(context: Context): EmoteShare = share ?: create(context.applicationContext).also { share = it }

    /** Frees every copy nothing shows now: the app's in the background, or
     *  Android wants memory back. */
    fun trimIdle() {
        share?.trimIdle()
    }

    /** As [trimIdle], once what's leaving the screen now has let go: a
     *  channel left. */
    fun trimIdleSoon() {
        if (share != null) main.post { trimIdle() }
    }

    private fun create(app: Context): EmoteShare {
        val scope = MainScope()
        return EmoteShare(
            load = { key, done ->
                // At once from Coil's memory cache when it's there, so a
                // still emote shows in the frame that asked for it.
                val job = scope.launch(Dispatchers.Main.immediate, start = CoroutineStart.UNDISPATCHED) {
                    val result = app.imageLoader.execute(EmoteImages.request(app, key.url, key.heightPx))
                    done((result as? SuccessResult)?.drawable)
                }
                ({ job.cancel() })
            },
            stillOf = { key -> app.imageLoader.memoryCache?.get(stillKey(key))?.bitmap },
            makeStill = { key, drawable ->
                snapshot(drawable)?.also { app.imageLoader.memoryCache?.set(stillKey(key), MemoryCache.Value(it)) }
            },
            scheduler = { delayMs, action ->
                main.postDelayed(action, delayMs)
                ({ main.removeCallbacks(action) })
            }
        )
    }

    private fun stillKey(key: EmoteShare.Key) =
        MemoryCache.Key("emote-still", mapOf("url" to key.url, "height" to key.heightPx.toString()))

    /** [drawable]'s frame now, drawn into a picture of its own size. */
    private fun snapshot(drawable: Drawable): Bitmap? {
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        if (width <= 0 || height <= 0) return null
        return runCatching {
            createBitmap(width, height).also { drawable.draw(android.graphics.Canvas(it)) }
        }.getOrNull()
    }
}

/**
 * [url] at [heightPx] tall, drawn from its shared copy (see [EmoteShare]):
 * moving, or its still frame while [held] (LocalEmotesStill) or until the
 * copy is ready. Alpha and a colour filter (an emote effect's shadow and
 * colours) are applied as it's drawn, never to the shared copy.
 */
internal class SharedEmotePainter(
    private val share: EmoteShare,
    private val key: EmoteShare.Key,
    held: Boolean
) : Painter(), RememberObserver {
    private var entry: EmoteShare.Entry? by mutableStateOf(null)
    private var heldNow by mutableStateOf(held)

    /** What this one counts as in its entry: moving or held still. */
    private var moving = false
    private var alpha = 1f
    private var colorFilter: ColorFilter? = null
    private var stillImage: Pair<Bitmap, ImageBitmap>? = null

    fun setHeld(value: Boolean) {
        if (heldNow == value) return
        heldNow = value
        val current = entry ?: return
        moving = !value
        share.setMoving(current, moving)
    }

    /** The picture's own height in pixels when it's smaller than asked for:
     *  Coil never enlarges one, so that's its real size (a channel's 1x1
     *  marker emote, say). Null when it's as big as asked, or not here yet. */
    val naturalHeightPx: Int?
        get() {
            val size = intrinsicSize
            if (size.isUnspecified || size.height <= 0f) return null
            return size.height.roundToInt().takeIf { it < key.heightPx }
        }

    /** Width over height, once the picture or its still frame is here. */
    val shape: Float?
        get() {
            val size = intrinsicSize
            if (size.isUnspecified || size.width <= 0f || size.height <= 0f) return null
            return size.width / size.height
        }

    override val intrinsicSize: Size
        get() {
            val current = entry ?: return Size.Unspecified
            current.drawable?.let { d ->
                if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) return Size(d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())
            }
            val still = current.still ?: return Size.Unspecified
            return Size(still.width.toFloat(), still.height.toFloat())
        }

    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        this.colorFilter = colorFilter
        return true
    }

    override fun DrawScope.onDraw() {
        val current = entry ?: return
        // Read, so every place showing it is redrawn when it asks.
        current.frame.intValue
        val drawable = current.drawable
        val still = current.still
        when {
            drawable != null && (drawable !is Animatable || !heldNow) -> drawShared(drawable)
            still != null -> drawImage(
                image = imageOf(still),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                alpha = alpha,
                colorFilter = colorFilter
            )
            // Held still with no still frame: its copy only while nothing
            // moves it, which would move it here too.
            drawable != null && !(drawable as Animatable).isRunning -> drawShared(drawable)
        }
    }

    private fun DrawScope.drawShared(drawable: Drawable) {
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        if (width <= 0 || height <= 0) return
        drawIntoCanvas { canvas ->
            if (alpha < 1f || colorFilter != null) {
                canvas.saveLayer(Rect(Offset.Zero, size), Paint().also { it.alpha = alpha; it.colorFilter = colorFilter })
            } else {
                canvas.save()
            }
            canvas.scale(size.width / width, size.height / height)
            drawable.draw(canvas.nativeCanvas)
            canvas.restore()
        }
    }

    private fun imageOf(still: Bitmap): ImageBitmap {
        stillImage?.let { (bitmap, image) -> if (bitmap === still) return image }
        return still.asImageBitmap().also { stillImage = still to it }
    }

    override fun onRemembered() {
        if (entry != null) return
        moving = !heldNow
        entry = share.acquire(key, moving)
    }

    override fun onForgotten() = release()

    override fun onAbandoned() = release()

    private fun release() {
        val current = entry ?: return
        entry = null
        share.release(current, moving)
    }
}

/**
 * The painter for an emote picture in a chat row, a Niconico comment or an
 * emote effect: [url] at [heightPx] tall, from its shared copy. [onShape]
 * hears its width over height once that's known, and its own height in
 * pixels if it's smaller than [heightPx] (see EmoteAspect).
 */
@Composable
internal fun rememberSharedEmotePainter(
    url: String,
    heightPx: Int,
    onShape: (ratio: Float, naturalHeightPx: Int?) -> Unit = { _, _ -> }
): Painter {
    val context = LocalContext.current
    val held = LocalEmotesStill.current
    val painter = remember(url, heightPx) {
        SharedEmotePainter(SharedEmotes.share(context), EmoteShare.Key(url, heightPx), held)
    }
    SideEffect { painter.setHeld(held) }
    val shape = painter.shape
    val natural = painter.naturalHeightPx
    val latestOnShape by rememberUpdatedState(onShape)
    LaunchedEffect(painter, shape, natural) {
        if (shape != null) latestOnShape(shape, natural)
    }
    return painter
}
