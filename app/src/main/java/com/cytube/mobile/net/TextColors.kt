package com.cytube.mobile.net

/**
 * This look's colours and nothing else of it, for TV: the text's own (or its
 * gradient) and the highlight behind it. No glow and no movement; nor its
 * size, weight or typeface, so a message takes up what it always did there.
 * A colour that changes over time stays the one it starts with, as a phone
 * draws it at rest. Null when the look has no colour in it.
 */
internal fun TextLook.colorsOnly(): TextLook? = TextLook(
    color = colorAt(0L)?.takeIf { it ushr 24 != 0 } ?: color,
    background = background,
    gradient = gradient
).takeIf { it != TextLook() }

/** The colour [t] of the way along a gradient's [colors] (0 its first, 1 its last). */
internal fun gradientColorAt(colors: List<Int>, t: Float): Int {
    val place = t.coerceIn(0f, 1f) * (colors.size - 1)
    val from = place.toInt()
    return lerpArgb(colors[from], colors[minOf(from + 1, colors.lastIndex)], place - from)
}

/** Each class's colours ([TextLook.colorsOnly]), without the classes that have none. */
internal fun Map<String, TextLook>.colorsOnly(): Map<String, TextLook> =
    entries.mapNotNull { (name, look) -> look.colorsOnly()?.let { name to it } }.toMap()
