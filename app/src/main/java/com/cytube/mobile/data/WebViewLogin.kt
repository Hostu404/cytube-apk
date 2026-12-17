package com.cytube.mobile.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import android.webkit.CookieManager
import androidx.core.content.edit
import com.cytube.mobile.di.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * The saved login as Compatibility View hands it to Android's WebView: the
 * Set-Cookie values to give CookieManager for [forLogin]'s base address, in
 * order; and those that take it away again ([forLogout]).
 *
 * For the whole site (Domain=cytu.be), not just the host the page is on:
 * the page's chat runs over a Socket.IO connection to another host
 * (cytu.be's socketconfig names one such as zip.cytu.be or bigapple.cytu.be,
 * depending on the channel), and a cookie for cytu.be alone
 * isn't sent there, so the page showed logged in while its chat joined
 * anonymously. CyTube sets the cookie the same way for the same reason
 * (webserver.js setAuthCookie: domain http.root-domain-dotted). Before it,
 * any host-only copy an earlier version left is taken away, so only the one
 * cookie is sent. Taking the login away takes both forms away.
 */
internal object CompatCookies {
    private const val ATTRIBUTES = "Path=/; Secure; HttpOnly; SameSite=Lax"

    fun forLogin(baseUrl: String, authCookie: String): List<String> {
        val host = baseUrl.toHttpUrlOrNull()?.host ?: return listOf("auth=$authCookie; $ATTRIBUTES")
        return listOf(
            "auth=; $ATTRIBUTES; Max-Age=0",
            "auth=$authCookie; Domain=$host; $ATTRIBUTES"
        )
    }

    /** The login taken back out of WebView: both forms [forLogin] can have
     *  left (the host-only one older versions set, and the site-wide one),
     *  expired. */
    fun forLogout(baseUrl: String): List<String> {
        val expired = "auth=; $ATTRIBUTES; Max-Age=0"
        val host = baseUrl.toHttpUrlOrNull()?.host ?: return listOf(expired)
        return listOf(expired, "$expired; Domain=$host")
    }
}

/**
 * The copy of the login Compatibility View gives Android's WebView (see
 * CompatCookies), kept to the same rules as the app's own copy.
 *
 * WebView keeps its cookies on disk, not encrypted, as a browser does, and
 * brings them back when the app next starts: session cookies too (Chromium's
 * WebView makes its cookie store with persist_session_cookies on). So a
 * login given to it would outlast the run it was given in, even one made
 * without "Stay signed in", which the app itself keeps in memory only: the
 * app then showed the user logged out, with no Log out to press, while
 * Compatibility View stayed logged in as them.
 *
 * So each time the app gives WebView the login, that's noted ([given]), with
 * whether it's a remembered one. As the next run starts ([startCheck]), one
 * that wasn't remembered, or that was but isn't saved any more (its key gone
 * after a Keystore reset, say), is taken back out. Logging out takes it out
 * too (AuthRepository.logout). A login the site set itself, by logging in on
 * the Compatibility View page, isn't the app's to take away, and is left.
 */
internal object WebViewLogin {
    private const val TAG = "CyTubeAuth"
    private const val PREFS = "cytube_webview_login"

    /** The check [startCheck] started, while it runs. */
    @Volatile private var check: Job? = null

    /** Compatibility View gave WebView the login; [remembered] when it's
     *  one kept for the next run too. A preferences write: fine on the main
     *  thread. */
    fun given(context: Context, remembered: Boolean) = note(context).given(remembered)

    /** The login is out of WebView again. */
    fun takenBack(context: Context) = note(context).takenBack()

    /**
     * As the app starts, in the background: takes out of WebView a login an
     * earlier run gave it that this run doesn't have (see the class doc and
     * [takeBackStaleLogin]). Compatibility View waits for it ([awaitCheck])
     * before it gives WebView a login, so this can never take away one given
     * in this run. Nothing to do (the usual case) costs one preferences read,
     * without starting WebView or opening the saved login.
     */
    fun startCheck(context: Context) {
        val app = context.applicationContext
        check = Graph.appScope.launch(Dispatchers.IO) {
            takeBackStaleLogin(
                note(app),
                // A Keystore round trip, so only asked when it matters. If it
                // can't be answered, the login is left: nothing says it's gone.
                savedLoginNow = { runCatching { Graph.auth(app).savedSession() != null }.getOrDefault(true) },
                remove = { remove(Graph.BASE_URL) }
            )
        }
    }

    /** Returns once [startCheck]'s check is done (at once if there's none). */
    suspend fun awaitCheck() {
        check?.join()
    }

    /**
     * Compatibility View is opening with no login: one the app gave WebView
     * earlier and couldn't take back then (no WebView at that moment, say)
     * is taken out now, so the page shows logged out as the app does. Off
     * the main thread.
     */
    fun forgetGiven(context: Context, baseUrl: String) {
        forgetGivenLogin(note(context)) { remove(baseUrl) }
    }

    /** Takes the login out of WebView's cookies, on disk as well; false if
     *  that couldn't be done (no WebView on the device just then, say). */
    fun remove(baseUrl: String): Boolean = runCatching {
        CookieManager.getInstance().apply {
            CompatCookies.forLogout(baseUrl).forEach { setCookie(baseUrl, it) }
            flush()
        }
    }.onFailure {
        Log.w(TAG, "couldn't take the login out of WebView (${it.javaClass.simpleName})")
    }.isSuccess

    private fun note(context: Context) = GivenLogin(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))
}

/** What's noted about the login the app gave WebView (see WebViewLogin), in
 *  [prefs]: whether there is one, and whether it was a remembered one. */
internal class GivenLogin(private val prefs: SharedPreferences) {
    val isGiven: Boolean get() = prefs.getBoolean(KEY_GIVEN, false)
    val remembered: Boolean get() = prefs.getBoolean(KEY_REMEMBERED, false)

    fun given(remembered: Boolean) = prefs.edit {
        putBoolean(KEY_GIVEN, true)
        putBoolean(KEY_REMEMBERED, remembered)
    }

    fun takenBack() = prefs.edit {
        remove(KEY_GIVEN)
        remove(KEY_REMEMBERED)
    }

    private companion object {
        const val KEY_GIVEN = "given"
        const val KEY_REMEMBERED = "remembered"
    }
}

/**
 * Whether a login the app gave WebView in an earlier run ([given]) has to
 * come out as this one starts: it wasn't a remembered one, or it was but
 * there's no saved login any more ([savedLoginNow]).
 */
internal fun staleAtStart(given: Boolean, remembered: Boolean, savedLoginNow: Boolean): Boolean =
    given && (!remembered || !savedLoginNow)

/**
 * The check as the app starts (see WebViewLogin.startCheck), apart for
 * testing: the login [note] says the app gave WebView is taken out with
 * [remove] when it's stale (see [staleAtStart]), and noted as taken out only
 * once that worked, so a failed try is made again next time. [savedLoginNow]
 * is asked only for a remembered one. True if it took one out.
 */
internal fun takeBackStaleLogin(note: GivenLogin, savedLoginNow: () -> Boolean, remove: () -> Boolean): Boolean {
    if (!note.isGiven) return false
    val remembered = note.remembered
    if (!staleAtStart(given = true, remembered = remembered, savedLoginNow = remembered && savedLoginNow())) return false
    if (!remove()) return false
    note.takenBack()
    return true
}

/**
 * With no login now (see WebViewLogin.forgetGiven), apart for testing: one
 * the app gave WebView earlier is taken out with [remove], and noted as
 * taken out once that worked. A login the site set itself was never noted,
 * so it's left alone. True if it took one out.
 */
internal fun forgetGivenLogin(note: GivenLogin, remove: () -> Boolean): Boolean {
    if (!note.isGiven || !remove()) return false
    note.takenBack()
    return true
}
