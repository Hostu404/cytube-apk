package com.cytube.mobile.player

import android.content.Context
import android.util.Log
import com.cytube.mobile.di.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** One of the YouTube apps ("clients") the app can say it is when it asks YouTube for a stream
 *  (see YouTubeResolver): its name and number, its version and user agent, and the rest of what
 *  goes in the request's context.client (device and OS), passed on as it is. */
data class YouTubeClient(
    val name: String,
    val id: Int,
    val version: String,
    val userAgent: String,
    val context: Map<String, Any> = emptyMap()
)

/** The clients to try, in order, and whether to try any at all. */
data class YouTubeClientSettings(val enabled: Boolean, val clients: List<YouTubeClient>) {
    val usable: Boolean get() = enabled && clients.isNotEmpty()
}

/**
 * Who the app says it is when it asks YouTube for a video's stream: the YouTube apps that yt-dlp
 * gets streams as without running YouTube's JavaScript or minting a token, tried in order.
 * YouTube changes what each one is handed from time to time, so they aren't fixed in the app: a
 * GitHub workflow (.github/workflows/youtube-clients.yml) copies yt-dlp's current ones into
 * youtube-clients.json in the repo once a day, and the app reads that file at most twice a day,
 * keeping the last good copy on the phone. Until it has one, or when the file can't be had or
 * doesn't check out, it uses [BUILT_IN]. With "enabled": false in the file (the workflow's doing
 * when yt-dlp has no such client any more, or yours by hand), every YouTube video plays in
 * YouTube's own embedded player instead.
 */
object YouTubeClients {

    private const val TAG = "CyTubeYouTube"
    const val URL = "https://raw.githubusercontent.com/Hostu404/cytube-apk/main/youtube-clients.json"
    private const val FILE_NAME = "youtube-clients.json"
    private const val REFRESH_MS = 12 * 60 * 60_000L
    private const val RETRY_MS = 60 * 60_000L
    private const val MAX_BYTES = 64L * 1024
    private const val MAX_CLIENTS = 5
    private const val MAX_CONTEXT = 16

    /** yt-dlp's (2026.12.12) when this was written: YouTube's Apple Vision Pro app. */
    val BUILT_IN = YouTubeClientSettings(
        enabled = true,
        clients = listOf(
            YouTubeClient(
                name = "VISIONOS",
                id = 101,
                version = "1.02",
                userAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 " +
                    "(KHTML, like Gecko) Version/26.0 Safari/605.1.15",
                context = linkedMapOf(
                    "deviceMake" to "Apple",
                    "deviceModel" to "RealityDevice17,1",
                    "osName" to "visionOS",
                    "osVersion" to "26.5.23O471"
                )
            )
        )
    )

    @Volatile
    var current: YouTubeClientSettings = BUILT_IN
        private set

    /** The copy kept on the phone (set by [start]). */
    @Volatile private var saved: File? = null

    /** When to look at GitHub next (wall-clock ms): 12 hours after the copy on the phone was
     *  fetched, or an hour after a look that came to nothing (offline, or the file not checking
     *  out). 0: as soon as the app starts. */
    @Volatile private var nextLookAt = 0L
    private val looking = AtomicBoolean(false)

    /** As the app starts, off the main thread: the copy kept on the phone, then GitHub if due. */
    fun start(context: Context) {
        val file = File(context.filesDir, FILE_NAME)
        saved = file
        Graph.appScope.launch(Dispatchers.IO) {
            if (file.exists()) runCatching {
                parse(file.readText())?.let { current = it }
                nextLookAt = file.lastModified() + REFRESH_MS
            }
            lookIfDue()
        }
    }

    /** Looks at GitHub if it's time (see [nextLookAt]), without waiting for it: as each YouTube
     *  video is looked up, for an app that's left running for days. */
    fun refreshIfDue() {
        if (due(System.currentTimeMillis())) Graph.appScope.launch(Dispatchers.IO) { lookIfDue() }
    }

    /** Due, or the clock has gone back past a whole wait (someone setting the date by hand). */
    private fun due(now: Long): Boolean = now >= nextLookAt || nextLookAt - now > REFRESH_MS

    private fun lookIfDue() {
        val file = saved ?: return
        val now = System.currentTimeMillis()
        if (!due(now) || !looking.compareAndSet(false, true)) return
        try {
            val text = fetch()
            val settings = text?.let(::parse)
            if (text == null || settings == null) {
                if (text != null) Log.w(TAG, "youtube-clients.json on GitHub doesn't check out; keeping what the app has")
                nextLookAt = now + RETRY_MS
                return
            }
            current = settings
            nextLookAt = now + REFRESH_MS
            runCatching {
                val temp = File(file.path + ".new")
                temp.writeText(text)
                if (!temp.renameTo(file)) temp.delete()
            }
            Log.i(TAG, "settings from GitHub: enabled=${settings.enabled} clients=${settings.clients.map { it.name }}")
        } finally {
            looking.set(false)
        }
    }

    /** The file on GitHub, or null if it can't be had (offline, not there yet, too big). */
    private fun fetch(): String? = runCatching {
        Graph.http.newCall(Request.Builder().url(URL).build()).execute().use { r ->
            if (!r.isSuccessful) null else r.peekBody(MAX_BYTES + 1).string().takeIf { it.length <= MAX_BYTES }
        }
    }.getOrNull()

    /**
     * [text] as settings, or null if it isn't a good file of them: anything out of place and the
     * whole file is ignored, rather than half used. Whatever it says, all it can change is what the
     * app tells www.youtube.com it is: where the request goes is fixed (see YouTubeResolver).
     */
    fun parse(text: String): YouTubeClientSettings? = runCatching {
        val json = JSONObject(text)
        val enabled = when (val e = json.opt("enabled")) {
            null -> true
            is Boolean -> e
            else -> return null
        }
        val list = when (val c = json.opt("clients")) {
            null -> JSONArray()
            is JSONArray -> c
            else -> return null
        }
        if (list.length() > MAX_CLIENTS) return null
        val clients = (0 until list.length()).map { i -> client(list.opt(i) as? JSONObject ?: return null) ?: return null }
        YouTubeClientSettings(enabled, clients)
    }.getOrNull()

    private fun client(o: JSONObject): YouTubeClient? {
        val name = o.opt("name") as? String ?: return null
        val id = o.opt("id") as? Int ?: return null
        val version = o.opt("version") as? String ?: return null
        val userAgent = o.opt("userAgent") as? String ?: return null
        if (!NAME.matches(name) || id !in 1..999 || !VERSION.matches(version) || !plain(userAgent, 400)) return null
        val raw = when (val c = o.opt("context")) {
            null -> JSONObject()
            is JSONObject -> c
            else -> return null
        }
        if (raw.length() > MAX_CONTEXT) return null
        val context = LinkedHashMap<String, Any>()
        for (key in raw.keys()) {
            if (!KEY.matches(key) || key in SET_BY_APP) return null
            when (val v = raw.get(key)) {
                is String -> if (plain(v, 120)) context[key] = v else return null
                is Int -> context[key] = v
                else -> return null
            }
        }
        return YouTubeClient(name, id, version, userAgent, context)
    }

    /** Printable ASCII only (no line breaks to smuggle a header in), 1 to [max] characters. */
    private fun plain(s: String, max: Int): Boolean = s.length in 1..max && s.all { it in ' '..'~' }

    private val NAME = Regex("^[A-Z][A-Z0-9_]{1,39}$")
    private val VERSION = Regex("^[0-9A-Za-z][0-9A-Za-z._-]{0,31}$")
    private val KEY = Regex("^[A-Za-z][A-Za-z0-9]{0,39}$")

    /** Filled in by YouTubeResolver itself, never from the file. */
    private val SET_BY_APP = setOf("clientName", "clientVersion", "userAgent", "hl", "gl", "visitorData")
}
