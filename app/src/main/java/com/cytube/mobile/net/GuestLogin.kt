package com.cytube.mobile.net

/**
 * Making sense of a refused guest login (the server's user.js guestLogin).
 * The server allows one guest login per IP address per minute, so a quick
 * reconnect is refused even with a perfectly good name. That needs a wait
 * and the same name again, not a different name, which would be refused
 * for the same reason.
 */
object GuestLogin {
    private val COOLDOWN = Regex("one per IP address per (\\d+) seconds", RegexOption.IGNORE_CASE)

    /** CyTube's longest name. */
    const val MAX_NAME = 20

    /** Whether CyTube takes [c] in a name. */
    fun isNameChar(c: Char): Boolean = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_' || c == '-'

    /** When the server last let us in as a guest, in any channel
     *  (elapsedRealtime); null when it hasn't since the app started. */
    @Volatile var joinedAtMs: Long? = null

    /** How long to wait before trying the same name again when [error] is
     *  the per-IP limit; null for any other refusal. */
    fun cooldownSeconds(error: String?): Int? =
        error?.let { COOLDOWN.find(it) }?.groupValues?.get(1)?.toIntOrNull()

    /** What's left of that wait of [limit] seconds, which runs from the last
     *  guest login: ours, [sinceOursMs] ago. All of it when there's none of
     *  ours in that time: it was someone else's, on the same network. */
    fun secondsLeft(limit: Int, sinceOursMs: Long?): Int =
        (limit - (sinceOursMs ?: 0L) / 1000).toInt().takeIf { it in 1..limit } ?: limit
}
