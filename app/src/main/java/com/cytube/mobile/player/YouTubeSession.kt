package com.cytube.mobile.player

import android.os.SystemClock
import android.util.Log
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.BufferedSource
import okio.ByteString.Companion.encodeUtf8
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * The app as a visitor to YouTube, for YouTubeResolver: the cookies YouTube's pages set and the
 * visitor ID they carry, got by opening a video's page once, the way a browser (and yt-dlp) does,
 * and sent with each request for a stream after it. Without them every request looks like a
 * stranger's, and YouTube soon answers by asking to sign in "to confirm you're not a bot".
 *
 * Only the start of the page is read, up to the visitor ID; the rest (a megabyte or so) isn't
 * downloaded. yt-dlp's consent cookie goes with it, so that in Europe the page isn't YouTube's
 * cookie-consent screen instead. All of it is kept in memory only, for the app's own requests to
 * youtube.com (not the embedded player's, which has its own, nor anything else), and the page is
 * opened afresh after [MAX_AGE_MS], or when YouTube asks to sign in all the same.
 */
internal object YouTubeSession {

    private const val TAG = "CyTubeYouTube"

    /** What the page is opened as: a desktop Chrome, as yt-dlp does. */
    const val PAGE_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val MAX_AGE_MS = 6 * 60 * 60_000L
    private const val TIMEOUT_SECONDS = 10L

    /** How far into the page the visitor ID may be (it's in the head), and how long it may be. */
    private const val MAX_PAGE_BYTES = 2L * 1024 * 1024
    private const val MAX_ID_BYTES = 2048L
    private val NEEDLE = "\"VISITOR_DATA\":\"".encodeUtf8()

    /** A visitor ID, and when it was got (by [clock]). */
    class Visitor(val id: String, val at: Long)

    @Volatile private var held: Visitor? = null

    /** The clock the session's age goes by, for tests to set. */
    internal var clock: () -> Long = { SystemClock.elapsedRealtime() }

    private val store = ArrayList<Cookie>()

    /** yt-dlp's: "accept all" on YouTube's cookie-consent screen, so it isn't shown. */
    private val CONSENT: Cookie = Cookie.Builder()
        .name("SOCS").value("CAI").domain("youtube.com").path("/").secure().build()

    /** Cookies for youtube.com and nowhere else, in memory. */
    val cookies: CookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (!isYouTube(url.host)) return
            val now = System.currentTimeMillis()
            synchronized(store) {
                for (c in cookies) {
                    store.removeAll { it.name == c.name && it.domain == c.domain && it.path == c.path }
                    if (c.expiresAt > now) store += c
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            if (!isYouTube(url.host)) return emptyList()
            val now = System.currentTimeMillis()
            val matching = synchronized(store) {
                store.removeAll { it.expiresAt <= now }
                store.filter { it.matches(url) }
            }
            // A consent cookie of YouTube's own that says yes stays; one that says no
            // ("CAA...", nothing chosen yet) gives way to yt-dlp's.
            return if (matching.any { it.name == "SOCS" && !it.value.startsWith("CAA") }) {
                matching
            } else {
                matching.filterNot { it.name == "SOCS" } + CONSENT
            }
        }
    }

    /** [http] with this session's cookies. */
    fun client(http: OkHttpClient): OkHttpClient = http.newBuilder().cookieJar(cookies).build()

    /**
     * The visitor ID to send, opening [videoId]'s page with [http] (a [client]) if there isn't a
     * fresh one. Null if it can't be had (the request then goes without, which works sometimes).
     */
    fun visitor(http: OkHttpClient, videoId: String): Visitor? {
        fresh()?.let { return it }
        synchronized(this) {
            fresh()?.let { return it }
            val id = runCatching { open(http, videoId) }
                .onFailure { Log.w(TAG, "couldn't open YouTube's page: ${it.message}") }
                .getOrNull() ?: return null
            Log.i(TAG, "opened YouTube's page: visitor ID of ${id.length} characters")
            return Visitor(id, clock()).also { held = it }
        }
    }

    private fun fresh(): Visitor? = held?.takeIf { clock() - it.at in 0 until MAX_AGE_MS }

    /** Starts again: a new visitor ID and new cookies at the next request. */
    fun forget() {
        held = null
        synchronized(store) { store.clear() }
    }

    private fun open(http: OkHttpClient, videoId: String): String {
        val request = Request.Builder()
            .url("https://www.youtube.com/watch?v=$videoId&bpctr=9999999999&has_verified=1")
            .header("User-Agent", PAGE_USER_AGENT)
            .header("Accept-Language", "en-us,en;q=0.5")
            .build()
        val call = http.newCall(request)
        call.timeout().timeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        return call.execute().use { resp ->
            val host = resp.request.url.host
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code} from $host")
            if (!isYouTube(host)) throw IllegalStateException("sent to $host")
            val source = resp.body?.source() ?: throw IllegalStateException("no page")
            visitorIdIn(source) ?: throw IllegalStateException("no visitor ID in it")
        }
    }

    /** The visitor ID in a YouTube page (its "VISITOR_DATA"), reading [source] only as far as
     *  that; null if it isn't in the first [MAX_PAGE_BYTES]. */
    internal fun visitorIdIn(source: BufferedSource): String? {
        val at = source.indexOf(NEEDLE, 0, MAX_PAGE_BYTES)
        if (at < 0) return null
        source.skip(at + NEEDLE.size)
        val end = source.indexOf('"'.code.toByte(), 0, MAX_ID_BYTES)
        if (end <= 0) return null
        val raw = source.readUtf8(end)
        // As written in the page's JSON, which may escape a character or two.
        val id = runCatching { JSONObject("{\"v\":\"$raw\"}").getString("v") }.getOrNull() ?: return null
        return id.takeIf { it.isNotEmpty() && it.all { c -> c in ' '..'~' } }
    }

    private fun isYouTube(host: String): Boolean = host == "youtube.com" || host.endsWith(".youtube.com")
}
