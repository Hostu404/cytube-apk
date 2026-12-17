package com.cytube.mobile.ui.channel

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** One shared copy per emote picture on screen (SharedEmotes). */
class EmoteShareTest {

    /** A picture, still or moving. */
    private open class Picture : Drawable() {
        override fun getIntrinsicWidth() = 40
        override fun getIntrinsicHeight() = 20
        override fun draw(canvas: Canvas) = Unit
        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSPARENT
    }

    private class Gif : Picture(), Animatable {
        var running = false
        override fun start() { running = true }
        override fun stop() { running = false }
        override fun isRunning() = running
    }

    /** Loads finished by hand, unless [instant] has the picture (Coil's memory cache). */
    private class Loads {
        val asked = mutableListOf<EmoteShare.Key>()
        val pending = mutableMapOf<EmoteShare.Key, (Drawable?) -> Unit>()
        var cancelled = 0
        var instant: Drawable? = null

        fun load(key: EmoteShare.Key, done: (Drawable?) -> Unit): () -> Unit {
            asked += key
            instant?.let { done(it); return {} }
            pending[key] = done
            return { cancelled++; pending.remove(key) }
        }

        fun finish(key: EmoteShare.Key, picture: Drawable?) = pending.remove(key)!!(picture)
    }

    private class Timers : EmoteShare.Scheduler {
        val due = mutableListOf<Runnable>()
        override fun after(delayMs: Long, action: Runnable): () -> Unit {
            due += action
            return { due.remove(action) }
        }

        fun runAll() = due.toList().also { due.clear() }.forEach { it.run() }
    }

    private val loads = Loads()
    private val timers = Timers()

    /** The moment each still frame was taken: whether its GIF was moving. */
    private val stillsTaken = mutableListOf<Boolean>()

    private fun share(maxIdle: Int = 32) = EmoteShare(
        load = loads::load,
        stillOf = { null },
        makeStill = { _, picture -> stillsTaken += (picture as Gif).running; null },
        scheduler = timers,
        maxIdle = maxIdle
    )

    private val gifKey = EmoteShare.Key("https://cdn.example/dance.gif", 77)

    @Test fun everythingShowingAPictureSharesOneCopy() {
        val share = share()
        val rows = List(20) { share.acquire(gifKey, moving = true) }
        assertEquals("one load for twenty rows", 1, loads.asked.size)
        val gif = Gif()
        loads.finish(gifKey, gif)
        assertTrue(rows.all { it === rows[0] && it.drawable === gif })
        assertEquals(1, share.size)
    }

    @Test fun eachPictureAndSizeHasItsOwn() {
        val share = share()
        share.acquire(gifKey, moving = true)
        share.acquire(gifKey.copy(heightPx = 154), moving = true)
        share.acquire(gifKey.copy(url = "https://cdn.example/wave.gif"), moving = true)
        assertEquals(3, loads.asked.size)
    }

    @Test fun aGifMovesWhileAnythingShowingItWantsItMoving() {
        val share = share()
        val nico = share.acquire(gifKey, moving = true)
        val gif = Gif()
        loads.finish(gifKey, gif)
        assertTrue(gif.running)
        val chat = share.acquire(gifKey, moving = false)
        assertTrue(gif.running)
        share.release(nico, moving = true)
        assertFalse("only a row held still shows it", gif.running)
        share.setMoving(chat, moving = true)
        assertTrue(gif.running)
    }

    @Test fun lightsDownHoldTheChatStillWhileNicoKeepsItMoving() {
        val share = share()
        val chatRows = List(3) { share.acquire(gifKey, moving = true) }
        val gif = Gif()
        loads.finish(gifKey, gif)
        // The lights go down: the chat's rows hold still.
        chatRows.forEach { share.setMoving(it, moving = false) }
        assertFalse(gif.running)
        // A Niconico comment over the video shows it: it moves for that.
        val comment = share.acquire(gifKey, moving = true)
        assertTrue(gif.running)
        share.release(comment, moving = true)
        assertFalse(gif.running)
        // The lights come back up.
        chatRows.forEach { share.setMoving(it, moving = true) }
        assertTrue(gif.running)
    }

    @Test fun aGifsStillFrameIsTakenOnceBeforeItMoves() {
        val share = share()
        repeat(5) { share.acquire(gifKey, moving = true) }
        loads.finish(gifKey, Gif())
        assertEquals("one still frame, taken before it started moving", listOf(false), stillsTaken)
    }

    @Test fun aStillPictureNeedsNoStillFrameAndNeverMoves() {
        val share = share()
        val key = EmoteShare.Key("https://cdn.example/smile.png", 77)
        val row = share.acquire(key, moving = true)
        val png = Picture()
        loads.finish(key, png)
        assertSame(png, row.drawable)
        assertTrue(stillsTaken.isEmpty())
    }

    @Test fun heldStillAloneItLoadsButNeverMoves() {
        val share = share()
        share.acquire(gifKey, moving = false)
        val gif = Gif()
        loads.finish(gifKey, gif)
        assertFalse(gif.running)
        assertEquals(listOf(false), stillsTaken)
    }

    @Test fun aPictureAlreadyInMemoryIsThereAtOnce() {
        val share = share()
        val png = Picture()
        loads.instant = png
        assertSame("in the frame that asked for it", png, share.acquire(gifKey, moving = true).drawable)
    }

    @Test fun aCopyNothingShowsIsKeptAWhileThenFreed() {
        val share = share()
        val row = share.acquire(gifKey, moving = true)
        val gif = Gif()
        loads.finish(gifKey, gif)
        share.release(row, moving = true)
        assertFalse(gif.running)
        assertEquals("kept for scrolling back", 1, share.size)
        val again = share.acquire(gifKey, moving = true)
        assertEquals("not loaded again", 1, loads.asked.size)
        assertSame(gif, again.drawable)
        assertTrue(gif.running)
        share.release(again, moving = true)
        timers.runAll()
        assertEquals("freed after its wait", 0, share.size)
        assertNull(again.drawable)
        share.acquire(gifKey, moving = true)
        assertEquals("loaded again once freed", 2, loads.asked.size)
    }

    @Test fun trimmingFreesOnlyWhatNothingShows() {
        val share = share()
        val shown = share.acquire(gifKey, moving = true)
        val other = EmoteShare.Key("https://cdn.example/wave.gif", 77)
        share.release(share.acquire(other, moving = true), moving = true)
        share.trimIdle()
        assertEquals(1, share.size)
        assertSame(shown, share.acquire(gifKey, moving = true))
    }

    @Test fun onlySoManyAreKeptOnceNothingShowsThem() {
        val share = share(maxIdle = 2)
        val keys = List(3) { EmoteShare.Key("https://cdn.example/$it.gif", 77) }
        keys.forEach { key -> share.release(share.acquire(key, moving = true), moving = true) }
        assertEquals("the oldest went", 2, share.size)
        share.acquire(keys[0], moving = true)
        assertEquals(4, loads.asked.size)
    }

    @Test fun aLoadForACopyAlreadyFreedIsDropped() {
        val share = share()
        val row = share.acquire(gifKey, moving = true)
        val done = loads.pending.getValue(gifKey)
        share.release(row, moving = true)
        share.trimIdle()
        assertEquals("its load was stopped", 1, loads.cancelled)
        // Had it finished all the same, nothing would keep or move it.
        val gif = Gif()
        done(gif)
        assertFalse(gif.running)
        assertNull(row.drawable)
        assertEquals(0, share.size)
    }

    @Test fun oneThatFailedIsTriedAgain() {
        val share = share()
        val row = share.acquire(gifKey, moving = true)
        loads.finish(gifKey, null)
        assertNull(row.drawable)
        share.acquire(gifKey, moving = true)
        assertEquals(2, loads.asked.size)
    }
}
