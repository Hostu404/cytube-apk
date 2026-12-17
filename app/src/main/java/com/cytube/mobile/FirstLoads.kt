package com.cytube.mobile

import kotlinx.coroutines.CompletableDeferred

/**
 * Loads by key (for OneFetchPerImage, an image's address) where the first
 * one goes alone. While it's under way, later loads of the same key wait for
 * it. Once a load of a key has succeeded, every later load of it goes ahead
 * at once, side by side with any others. They don't wait for each other, as
 * they would queued behind one lock.
 *
 * A first load that fails or is given up (its chat row scrolled away) lets
 * one of those waiting take its place, and the rest wait for that one. So
 * there's never more than one load of a key under way until one of them
 * has succeeded.
 *
 * Up to [maxLoaded] keys are remembered as loaded, then the list starts
 * over. A forgotten key costs its next loads one wait, nothing more.
 */
internal class FirstLoads<K : Any>(private val maxLoaded: Int = 2_000) {

    /** The first load of a key, while it's under way: done when it's over. */
    private val underWay = HashMap<K, CompletableDeferred<Unit>>()

    /** Keys a load has succeeded for. */
    private val loaded = HashSet<K>()

    /**
     * Runs [load] for [key] once it may go: at once if [key] has loaded
     * before or nothing else is loading it, with no suspending first, so an
     * image Coil has in memory is still shown in the frame that asked for it.
     * Otherwise after the load under way is over. [succeeded] says whether a
     * result counts as loaded.
     */
    suspend fun <R> load(key: K, succeeded: (R) -> Boolean, load: suspend () -> R): R {
        while (true) {
            val isFirst: Boolean
            val firstDone = synchronized(this) {
                if (key in loaded) {
                    isFirst = false
                    null
                } else {
                    val other = underWay[key]
                    isFirst = other == null
                    other ?: CompletableDeferred<Unit>().also { underWay[key] = it }
                }
            }
            when {
                // Loaded before: go ahead, alongside any others.
                firstDone == null -> return load()
                // Another load is first: wait for it, then look again.
                !isFirst -> firstDone.await()
                // This one is first.
                else -> try {
                    val result = load()
                    if (succeeded(result)) synchronized(this) {
                        if (loaded.size >= maxLoaded) loaded.clear()
                        loaded += key
                    }
                    return result
                } finally {
                    synchronized(this) { underWay.remove(key) }
                    firstDone.complete(Unit)
                }
            }
        }
    }
}
