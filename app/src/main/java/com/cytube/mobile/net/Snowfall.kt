package com.cytube.mobile.net

import androidx.compose.runtime.Immutable
import org.jsoup.Jsoup

/**
 * How a class the channel's CSS floats over its page moves (see
 * EmoteEffects.floating): falling snow, as the common pure-CSS snowflakes
 * do it: fixed to the screen, falling over [fallMs] while swaying
 * [swayPx] CSS px to the side and back, tilting [tiltDeg] either way, every
 * [swayMs].
 */
@Immutable
data class Floater(
    val fallMs: Long,
    val swayPx: Float = 0f,
    val swayMs: Long = 0L,
    val tiltDeg: Float = 0f,
    /** ARGB; null for white. */
    val color: Int? = null
)

/**
 * Snow falling over a channel, as its notice and CSS make it fall over its
 * page: the flakes (each a character or two, ❅ or ❆, from the notice's
 * floating elements) and how they move (see [Floater]). A light copy:
 * at most [MAX_FLAKES] of them, however many the notice has.
 */
@Immutable
data class Snowfall(val flakes: List<String>, val floater: Floater) {
    companion object {
        const val MAX_FLAKES = 24
        private const val MAX_NOTICE_CHARS = 200_000
        private const val MAX_SCANNED = 400

        /** The snow [motd] (the channel's notice) makes fall, with the
         *  classes the CSS floats ([floaters]); null for none. Only flakes
         *  that are text: a picture would cost a decode for every one. */
        fun from(motd: String, floaters: Map<String, Floater>): Snowfall? {
            if (floaters.isEmpty() || motd.isBlank()) return null
            val body = runCatching { Jsoup.parseBodyFragment(motd.take(MAX_NOTICE_CHARS)).body() }.getOrNull() ?: return null
            val flakes = ArrayList<String>()
            var floater: Floater? = null
            for (el in body.allElements) {
                val cls = el.classNames().firstOrNull { it in floaters } ?: continue
                if (el.children().isNotEmpty()) continue
                val glyph = el.text().trim().filter { !it.isISOControl() && it !in BIDI }
                if (glyph.isEmpty() || glyph.codePointCount(0, glyph.length) > 3) continue
                if (floater == null) floater = floaters[cls]
                flakes += glyph
                if (flakes.size >= MAX_SCANNED) break
            }
            if (flakes.isEmpty() || floater == null) return null
            // A few of them, spread over all of them (each kind gets a turn).
            val picked = if (flakes.size <= MAX_FLAKES) flakes else List(MAX_FLAKES) { flakes[it * flakes.size / MAX_FLAKES] }
            return Snowfall(picked, floater)
        }

        private val BIDI = setOf('\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E', '\u2066', '\u2067', '\u2068', '\u2069', '\u061C')
    }
}
