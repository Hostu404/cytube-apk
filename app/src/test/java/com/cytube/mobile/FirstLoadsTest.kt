package com.cytube.mobile

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds

/** One image's loads in OneFetchPerImage: an emote shown in many chat rows. */
class FirstLoadsTest {

    /** Until [condition] holds, giving the loads started meanwhile their turn. */
    private suspend fun until(condition: () -> Boolean) = withTimeout(5_000.milliseconds) {
        while (!condition()) yield()
    }

    /** Turns enough for any load that could start meanwhile to have started. */
    private suspend fun settle() = repeat(50) { yield() }

    /** What counts as loaded here: Coil's SuccessResult, in the app. */
    private val ok: (String) -> Boolean = { it == "ok" }

    @Test fun `the first load of an image goes alone and the others wait for it`() = runBlocking {
        val loads = FirstLoads<String>()
        val started = AtomicInteger()
        val firstMayFinish = CompletableDeferred<Unit>()
        val first = async { loads.load("gif", ok) { started.incrementAndGet(); firstMayFinish.await(); "ok" } }
        until { started.get() == 1 }
        val others = List(4) { async { loads.load("gif", ok) { started.incrementAndGet(); "ok" } } }
        settle()
        assertEquals("only the first downloads it", 1, started.get())
        firstMayFinish.complete(Unit)
        assertEquals("ok", first.await())
        assertEquals(List(4) { "ok" }, others.awaitAll())
        assertEquals(5, started.get())
    }

    @Test fun `once it has loaded, the ones that waited go ahead side by side`() = runBlocking {
        // Every row showing a GIF decodes its own copy (Coil keeps only still
        // images in memory), so none may wait for another's to finish.
        val loads = FirstLoads<String>()
        val started = AtomicInteger()
        val firstMayFinish = CompletableDeferred<Unit>()
        val othersMayFinish = CompletableDeferred<Unit>()
        val first = async { loads.load("gif", ok) { started.incrementAndGet(); firstMayFinish.await(); "ok" } }
        until { started.get() == 1 }
        val others = List(4) {
            async { loads.load("gif", ok) { started.incrementAndGet(); othersMayFinish.await(); "ok" } }
        }
        settle()
        firstMayFinish.complete(Unit)
        first.await()
        // All four under way together, before any of them has finished.
        until { started.get() == 5 }
        othersMayFinish.complete(Unit)
        assertEquals(List(4) { "ok" }, others.awaitAll())
    }

    @Test fun `an image loaded before goes ahead at once, alongside one under way`() = runBlocking {
        val loads = FirstLoads<String>()
        assertEquals("ok", loads.load("gif", ok) { "ok" })
        val mayFinish = CompletableDeferred<Unit>()
        var ran = 0
        // Started where they're asked for, as Coil's memory cache lookup is: a
        // load that suspended first couldn't show a cached image in that frame.
        val one = launch(start = CoroutineStart.UNDISPATCHED) {
            loads.load("gif", ok) { ran++; mayFinish.await(); "ok" }
        }
        assertEquals(1, ran)
        val two = launch(start = CoroutineStart.UNDISPATCHED) {
            loads.load("gif", ok) { ran++; mayFinish.await(); "ok" }
        }
        assertEquals("the second didn't wait for the first", 2, ran)
        mayFinish.complete(Unit)
        one.join()
        two.join()
    }

    @Test fun `an image nothing else is loading goes ahead at once too`() = runBlocking {
        val loads = FirstLoads<String>()
        var ran = false
        val load = launch(start = CoroutineStart.UNDISPATCHED) { loads.load("gif", ok) { ran = true; "ok" } }
        assertTrue(ran)
        load.join()
    }

    @Test fun `different images don't wait for each other`() = runBlocking {
        val loads = FirstLoads<String>()
        val started = AtomicInteger()
        val mayFinish = CompletableDeferred<Unit>()
        val all = listOf("a", "b", "c").map { url ->
            async { loads.load(url, ok) { started.incrementAndGet(); mayFinish.await(); "ok" } }
        }
        until { started.get() == 3 }
        mayFinish.complete(Unit)
        assertEquals(List(3) { "ok" }, all.awaitAll())
    }

    @Test fun `a first load that fails hands over to one of those waiting`() = runBlocking {
        val loads = FirstLoads<String>()
        val started = AtomicInteger()
        val firstMayFinish = CompletableDeferred<Unit>()
        val secondMayFinish = CompletableDeferred<Unit>()
        val first = async { loads.load("gif", ok) { started.incrementAndGet(); firstMayFinish.await(); "failed" } }
        until { started.get() == 1 }
        val others = List(3) {
            async {
                loads.load("gif", ok) {
                    if (started.incrementAndGet() == 2) secondMayFinish.await()
                    "ok"
                }
            }
        }
        settle()
        firstMayFinish.complete(Unit)
        assertEquals("failed", first.await())
        until { started.get() == 2 }
        settle()
        assertEquals("one took its place, and the others wait for that one", 2, started.get())
        secondMayFinish.complete(Unit)
        assertEquals(List(3) { "ok" }, others.awaitAll())
        assertEquals(4, started.get())
    }

    @Test fun `a first load given up hands over too, and no one is left waiting`() = runBlocking {
        val loads = FirstLoads<String>()
        val started = AtomicInteger()
        val first = async { loads.load("gif", ok) { started.incrementAndGet(); awaitCancellation() } }
        until { started.get() == 1 }
        val others = List(3) { async { loads.load("gif", ok) { started.incrementAndGet(); "ok" } } }
        settle()
        assertEquals(1, started.get())
        first.cancel()
        assertEquals(List(3) { "ok" }, withTimeout(5_000.milliseconds) { others.awaitAll() })
        assertEquals(4, started.get())
    }

    @Test fun `one that gives up waiting doesn't hold up the rest`() = runBlocking {
        val loads = FirstLoads<String>()
        val firstMayFinish = CompletableDeferred<Unit>()
        var leaverRan = false
        val first = async { loads.load("gif", ok) { firstMayFinish.await(); "ok" } }
        settle()
        val leaver = async { loads.load("gif", ok) { leaverRan = true; "ok" } }
        val stayer = async { loads.load("gif", ok) { "ok" } }
        settle()
        leaver.cancel()
        firstMayFinish.complete(Unit)
        assertEquals("ok", first.await())
        assertEquals("ok", withTimeout(5_000.milliseconds) { stayer.await() })
        assertFalse(leaverRan)
    }

    @Test fun `past its limit it forgets what loaded, which costs one wait`() = runBlocking {
        val loads = FirstLoads<String>(maxLoaded = 2)
        loads.load("a", ok) { "ok" }
        loads.load("b", ok) { "ok" }
        loads.load("c", ok) { "ok" }   // Full: starts over, with "c" alone.

        // "a" forgotten: a second load waits for the one under way again.
        val started = AtomicInteger()
        val mayFinish = CompletableDeferred<Unit>()
        val first = async { loads.load("a", ok) { started.incrementAndGet(); mayFinish.await(); "ok" } }
        until { started.get() == 1 }
        val second = async { loads.load("a", ok) { started.incrementAndGet(); "ok" } }
        settle()
        assertEquals(1, started.get())
        mayFinish.complete(Unit)
        assertEquals("ok", first.await())
        assertEquals("ok", second.await())

        // "c" still known: a second load goes ahead alongside one under way.
        val cMayFinish = CompletableDeferred<Unit>()
        var cRan = 0
        val c1 = launch(start = CoroutineStart.UNDISPATCHED) { loads.load("c", ok) { cRan++; cMayFinish.await(); "ok" } }
        val c2 = launch(start = CoroutineStart.UNDISPATCHED) { loads.load("c", ok) { cRan++; cMayFinish.await(); "ok" } }
        assertEquals(2, cRan)
        cMayFinish.complete(Unit)
        c1.join()
        c2.join()
    }
}
