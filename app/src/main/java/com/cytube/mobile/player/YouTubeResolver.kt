package com.cytube.mobile.player

import android.os.SystemClock
import android.util.Log
import androidx.media3.common.MimeTypes
import com.cytube.mobile.net.TextTrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * YouTube in the app's own player, with no NewPipe: one request to YouTube's player API
 * (www.youtube.com/youtubei/v1/player), saying the app is one of the YouTube apps in
 * YouTubeClients, for the video's HLS stream: a playlist of qualities from 144p up, which Media3
 * plays like any other. It's the way yt-dlp gets a video when it can't run YouTube's JavaScript,
 * and like yt-dlp it asks as a returning visitor, with the cookies and visitor ID a YouTube page
 * gave it (YouTubeSession): asked cold, YouTube soon wants it to sign in to show it's not a bot.
 *
 * YouTube can stop handing streams out this way whenever it likes, so nothing hangs on it: a video
 * that can't be had like this (a "made for kids" one, say), or whose stream doesn't play or doesn't
 * start, plays in YouTube's own embedded player instead (ChannelViewModel.reportPlaybackFailure),
 * and after [GIVE_UP_AFTER] failures in a row the app stops trying it for [PAUSE_MS] (see [inUse]).
 * Live streams always play in the embedded player (MediaTypes.playerFor).
 */
object YouTubeResolver {

    private const val TAG = "CyTubeYouTube"
    private const val PLAYER_API = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private const val TIMEOUT_SECONDS = 10L
    private val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")
    private val JSON = "application/json".toMediaType()

    /** yt-dlp's test for the player JavaScript's "n" puzzle in a stream's address, which it
     *  can't use a stream with unless it solves; nor can the app, which doesn't try. */
    private val N_CHALLENGE = Regex("/n/[^/]+/")

    /** The stream's quality label: the player picks among HLS's qualities itself. */
    const val LABEL = "HLS"

    /** Failures in a row (lookups, or streams that wouldn't play or start) before a pause. */
    const val GIVE_UP_AFTER = 3
    const val PAUSE_MS = 60 * 60_000L

    data class Resolved(
        val url: String,
        val mimeType: String,
        val label: String,
        val client: String,
        /** The video's captions, for the CC button (see [captionTracks]). */
        val textTracks: List<TextTrackSource> = emptyList()
    )

    /** At most this many caption tracks: see [captionTracks]. */
    private const val MAX_CAPTION_TRACKS = 4
    private const val PLAYLIST_TIMEOUT_SECONDS = 5L
    private const val MAX_PLAYLIST_BYTES = 256L * 1024

    private val cache = TimedCache<String, Resolved>(ttlMs = 10 * 60 * 1000L, evictAboveSize = 50)

    /** Drops [id]'s stream after it failed to play: see StreamResolvers.invalidate. */
    fun invalidate(id: String) = cache.remove(id)

    /** [id]'s stream if there's a fresh one, without any network work. */
    fun cached(id: String): Resolved? = cache.get(id)

    /** The clock the pause goes by, for tests to set. */
    internal var clock: () -> Long = { SystemClock.elapsedRealtime() }

    private var failuresRunning = 0
    @Volatile private var pausedUntil = 0L

    /** Whether to play YouTube in the app's own player at all: its settings say so, and it hasn't
     *  just failed [GIVE_UP_AFTER] times running (then not for [PAUSE_MS]). */
    fun inUse(): Boolean = YouTubeClients.current.usable && clock() >= pausedUntil

    /** A YouTube video failed here: its lookup, or its stream, which wouldn't play or start. */
    @Synchronized
    fun failed() {
        failuresRunning++
        if (failuresRunning >= GIVE_UP_AFTER) {
            failuresRunning = 0
            pausedUntil = clock() + PAUSE_MS
            Log.w(TAG, "$GIVE_UP_AFTER YouTube videos running wouldn't play here; the embedded player for the next hour")
        }
    }

    /** A YouTube video got going here. */
    @Synchronized
    fun worked() {
        failuresRunning = 0
    }

    suspend fun resolve(http: OkHttpClient, id: String): Result<Resolved> = withContext(Dispatchers.IO) {
        if (!VIDEO_ID.matches(id)) {
            Log.w(TAG, "rejected malformed YouTube video id ($id)")
            return@withContext Result.failure(IllegalArgumentException("Invalid YouTube video id"))
        }
        cache.get(id)?.let { return@withContext Result.success(it) }
        YouTubeClients.refreshIfDue()
        val settings = YouTubeClients.current
        if (!settings.usable) return@withContext Result.failure(IllegalStateException("switched off"))
        // As a returning visitor (see YouTubeSession), as yt-dlp asks.
        val session = YouTubeSession.client(http)
        var visitor = YouTubeSession.visitor(session, id)
        val reasons = ArrayList<String>()
        for (client in settings.clients) {
            var result = runCatching { lookUp(session, client, id, visitor?.id) }
            // Asked to show it's not a bot all the same: once, as a new visitor, unless it
            // only just became one.
            if (isBotCheck(result.exceptionOrNull()) && visitor != null && YouTubeSession.clock() - visitor.at > FRESH_MS) {
                Log.i(TAG, "$id as ${client.name}: bot check; opening YouTube's page again")
                YouTubeSession.forget()
                visitor = YouTubeSession.visitor(session, id)
                result = runCatching { lookUp(session, client, id, visitor?.id) }
            }
            result
                .onSuccess {
                    Log.i(TAG, "resolved $id as ${client.name}, ${it.textTracks.size} caption tracks fetched separately")
                    cache.put(id, it)
                    return@withContext Result.success(it)
                }
                .onFailure {
                    Log.w(TAG, "$id as ${client.name}: ${it.message}")
                    reasons += "${client.name}: ${it.message}"
                }
        }
        Result.failure(IllegalStateException(reasons.joinToString("; ")))
    }

    /** YouTube didn't believe it: "Sign in to confirm you're not a bot". */
    internal fun isBotCheck(e: Throwable?): Boolean =
        e is NotPlayable && e.status == "LOGIN_REQUIRED" && e.reason.contains("bot", ignoreCase = true)

    /** How new a visitor has to be for a bot check not to be worth a new one. */
    private const val FRESH_MS = 60_000L

    /** YouTube's answer wasn't OK: its [status], and [reason] when it gave one. */
    internal class NotPlayable(val status: String, val reason: String) :
        IllegalStateException(listOf(status, reason).filter { it.isNotBlank() }.joinToString(": "))

    private fun lookUp(http: OkHttpClient, client: YouTubeClient, id: String, visitorId: String?): Resolved {
        val request = Request.Builder()
            .url(PLAYER_API)
            .header("X-YouTube-Client-Name", client.id.toString())
            .header("X-YouTube-Client-Version", client.version)
            .header("Origin", "https://www.youtube.com")
            .header("User-Agent", client.userAgent)
            .apply { if (visitorId != null) header("X-Goog-Visitor-Id", visitorId) }
            .post(requestBody(client, id).toRequestBody(JSON))
            .build()
        val call = http.newCall(request)
        call.timeout().timeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        val body = call.execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        val hls = hlsUrl(body)
        // Captions never stop the video itself resolving. YouTube's own listed
        // separately, unless the stream has captions in it, which the player
        // lists by itself (both, and the CC menu would have each twice).
        var captions = runCatching { captionTracks(body, Locale.getDefault().language) }
            .onFailure { Log.w(TAG, "captions skipped for $id: ${it.message}") }
            .getOrDefault(emptyList())
        if (captions.isNotEmpty() && streamHasCaptions(http, hls)) {
            Log.i(TAG, "$id: captions in the stream itself")
            captions = emptyList()
        }
        return Resolved(hls, MimeTypes.APPLICATION_M3U8, LABEL, client.name, captions)
    }

    /**
     * The video's caption tracks in the player API's answer [body], as the CC button offers them:
     * ones people wrote before YouTube's automatic ones, and the phone's language ([language])
     * first within each, so turning CC on picks the likeliest. Only the phone's language and
     * English (or, with neither, the first couple), [MAX_CAPTION_TRACKS] at most: a popular video
     * can have dozens. As WebVTT (fmt=vtt, which isn't one of the signed parameters), as the CC
     * button reads CyTube's own. Ones on a page not YouTube's are left out, and so are ones that
     * need a token (yt-dlp's test: an "xpe" or "xpv" experiment in the address).
     */
    internal fun captionTracks(body: String, language: String): List<TextTrackSource> {
        val list = JSONObject(body).optJSONObject("captions")
            ?.optJSONObject("playerCaptionsTracklistRenderer")
            ?.optJSONArray("captionTracks") ?: return emptyList()
        class Track(val url: String, val language: String, val auto: Boolean)
        val usable = (0 until list.length()).mapNotNull { i ->
            val t = list.optJSONObject(i) ?: return@mapNotNull null
            val base = t.optString("baseUrl").toHttpUrlOrNull() ?: return@mapNotNull null
            if (!base.isHttps || !(base.host == "youtube.com" || base.host.endsWith(".youtube.com"))) return@mapNotNull null
            val experiments = base.queryParameterValues("exp").flatMap { it.orEmpty().split(',') }
            if ("xpe" in experiments || "xpv" in experiments) return@mapNotNull null
            val code = t.optString("languageCode")
            if (code.isBlank()) return@mapNotNull null
            Track(base.newBuilder().setQueryParameter("fmt", "vtt").build().toString(), code, t.optString("kind") == "asr")
        }
            .distinctBy { it.language to it.auto }
            .sortedWith(compareBy<Track> { it.auto }.thenBy { primary(it.language) != language })
        val wanted = usable.filter { primary(it.language) == language || primary(it.language) == "en" }
            .ifEmpty { usable.take(2) }
            .take(MAX_CAPTION_TRACKS)
        return wanted.map { t ->
            val name = Locale.forLanguageTag(t.language).getDisplayName(Locale.getDefault())
                .ifBlank { t.language }
                .replaceFirstChar { it.titlecase(Locale.getDefault()) }
            TextTrackSource(
                url = t.url,
                contentType = "text/vtt",
                name = if (t.auto) "$name (auto-generated)" else name,
                isDefault = false
            )
        }
    }

    private fun primary(tag: String): String = Locale.forLanguageTag(tag).language

    /** Whether the HLS playlist at [url] has captions of its own; false if it can't be had (the
     *  player will say why, if it can't have it either). */
    private fun streamHasCaptions(http: OkHttpClient, url: String): Boolean = runCatching {
        val call = http.newCall(Request.Builder().url(url).build())
        call.timeout().timeout(PLAYLIST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        call.execute().use { r -> r.isSuccessful && hasCaptions(r.peekBody(MAX_PLAYLIST_BYTES).string()) }
    }.getOrDefault(false)

    /** Whether an HLS playlist lists captions (subtitles, or captions inside the video). */
    internal fun hasCaptions(playlist: String): Boolean =
        playlist.contains("TYPE=SUBTITLES") || playlist.contains("TYPE=CLOSED-CAPTIONS")

    /** What the player API is sent: as yt-dlp sends it, for [client]. */
    internal fun requestBody(client: YouTubeClient, id: String): String {
        val context = JSONObject()
        for ((key, value) in client.context) context.put(key, value)
        context.put("clientName", client.name)
            .put("clientVersion", client.version)
            .put("userAgent", client.userAgent)
            .put("hl", "en")
            .put("timeZone", "UTC")
            .put("utcOffsetMinutes", 0)
        return JSONObject()
            .put("context", JSONObject().put("client", context))
            .put("videoId", id)
            .put(
                "playbackContext",
                JSONObject().put("contentPlaybackContext", JSONObject().put("html5Preference", "HTML5_PREF_WANTS"))
            )
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
            .toString()
    }

    /**
     * The HLS stream's address in the player API's answer [body], or why there isn't one to use:
     * YouTube didn't say OK (with its reason: a bot check, a video that's private, gone, made for
     * kids...), it's live, there's no HLS stream, or the stream is somewhere other than Google's
     * video servers or needs YouTube's JavaScript.
     */
    internal fun hlsUrl(body: String): String {
        val json = runCatching { JSONObject(body) }.getOrNull()
            ?: throw IllegalStateException("not an answer from the player API")
        val playability = json.optJSONObject("playabilityStatus")
        val status = playability?.optString("status").orEmpty()
        if (status != "OK") throw NotPlayable(status.ifBlank { "no status" }, playability?.optString("reason").orEmpty())
        if (json.optJSONObject("videoDetails")?.optBoolean("isLive") == true) throw IllegalStateException("live")
        val url = json.optJSONObject("streamingData")?.optString("hlsManifestUrl").orEmpty()
        if (url.isBlank()) throw IllegalStateException("no HLS stream")
        val uri = runCatching { URI(url) }.getOrNull() ?: throw IllegalStateException("HLS stream address doesn't parse")
        val host = uri.host.orEmpty()
        if (uri.scheme != "https" || !(host == "googlevideo.com" || host.endsWith(".googlevideo.com"))) {
            throw IllegalStateException("HLS stream on an unexpected host ($host)")
        }
        if (N_CHALLENGE.containsMatchIn(uri.rawPath.orEmpty())) throw IllegalStateException("HLS stream needs YouTube's JavaScript")
        return url
    }
}
