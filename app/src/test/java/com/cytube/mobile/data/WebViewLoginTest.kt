package com.cytube.mobile.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The login Compatibility View gives WebView, across runs of the app: what's
 * noted (kept on disk, like WebView's own cookies) and what the start of each
 * run does with it (WebViewLogin.startCheck, through takeBackStaleLogin).
 */
class WebViewLoginTest {

    /** Preferences on "disk": the same instance stands for every run. */
    private val disk = MemoryPreferences()

    /** WebView's cookie store, which also lasts from run to run. */
    private val webView = mutableSetOf<String>()

    /** Whether WebView can be reached at the moment (it can't on some
     *  devices, or while it's being updated). */
    private var webViewThere = true
    private var removals = 0

    private val remove: () -> Boolean = {
        removals++
        if (webViewThere) {
            webView.remove("auth")
            true
        } else {
            false
        }
    }

    /** Compatibility View opening with a login: it's given to WebView and noted. */
    private fun compatibilityViewGives(remembered: Boolean) {
        webView += "auth"
        GivenLogin(disk).given(remembered)
    }

    /** The start of a run: what WebViewLogin.startCheck does. */
    private fun startRun(savedLoginNow: () -> Boolean = { fail("the saved login needn't be opened"); true }) =
        takeBackStaleLogin(GivenLogin(disk), savedLoginNow, remove)

    @Test fun aLoginNotKeptIsTakenOutOfWebViewWhenTheAppNextStarts() {
        compatibilityViewGives(remembered = false)
        assertTrue("WebView has it for the rest of this run", "auth" in webView)

        assertTrue(startRun())
        assertFalse("gone from WebView", "auth" in webView)
        assertFalse("and noted as gone", GivenLogin(disk).isGiven)

        // The run after that: nothing left to do, and WebView isn't touched.
        assertFalse(startRun())
        assertEquals(1, removals)
    }

    @Test fun aRememberedLoginStillSavedStays() {
        compatibilityViewGives(remembered = true)
        assertFalse(startRun(savedLoginNow = { true }))
        assertTrue("auth" in webView)
        assertTrue("still noted, for when it does go", GivenLogin(disk).isGiven)
        assertEquals(0, removals)
    }

    @Test fun aRememberedLoginThatCantBeReadAnyMoreComesOutToo() {
        // Its key gone after a Keystore reset, say: the app now shows no login.
        compatibilityViewGives(remembered = true)
        assertTrue(startRun(savedLoginNow = { false }))
        assertFalse("auth" in webView)
    }

    @Test fun withNoWebViewAtStartItsTriedAgainNextTime() {
        compatibilityViewGives(remembered = false)
        webViewThere = false
        assertFalse(startRun())
        assertTrue("still in WebView", "auth" in webView)
        assertTrue("so still noted", GivenLogin(disk).isGiven)

        webViewThere = true
        assertTrue(startRun())
        assertFalse("auth" in webView)
        assertFalse(GivenLogin(disk).isGiven)
    }

    @Test fun loggingInAgainWithoutStayingSignedInCountsAsNotKept() {
        compatibilityViewGives(remembered = true)
        compatibilityViewGives(remembered = false)
        assertTrue(startRun())
        assertFalse("auth" in webView)
    }

    @Test fun aLoginTheSiteSetItselfIsLeftAlone() {
        // Logged in on the Compatibility View page itself: never noted.
        webView += "auth"
        assertFalse(startRun())
        assertFalse(forgetGivenLogin(GivenLogin(disk), remove))
        assertTrue("auth" in webView)
        assertEquals(0, removals)
    }

    @Test fun openingCompatibilityViewWithNoLoginTakesOutOneTheAppLeft() {
        compatibilityViewGives(remembered = true)
        assertTrue(forgetGivenLogin(GivenLogin(disk), remove))
        assertFalse("auth" in webView)
        assertFalse(GivenLogin(disk).isGiven)
        // Nothing noted any more: nothing more to take out.
        assertFalse(forgetGivenLogin(GivenLogin(disk), remove))
        assertEquals(1, removals)
    }

    @Test fun loggingOutLeavesNothingForTheNextStart() {
        compatibilityViewGives(remembered = true)
        // AuthRepository.logout: out of WebView, then noted.
        assertTrue(remove())
        GivenLogin(disk).takenBack()
        assertFalse(startRun())
        assertEquals(1, removals)
    }
}

/** SharedPreferences in memory, applied at once. */
private class MemoryPreferences : SharedPreferences {
    private val values = HashMap<String, Any?>()

    override fun getAll(): Map<String, *> = HashMap(values)
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: Set<String>?) = values[key] as Set<String>? ?: defValues
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun contains(key: String) = key in values
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val changes = HashMap<String, Any?>()
        private val removed = HashSet<String>()
        private var clear = false
        override fun putString(key: String, value: String?) = apply { changes[key] = value }
        override fun putStringSet(key: String, value: Set<String>?) = apply { changes[key] = value }
        override fun putInt(key: String, value: Int) = apply { changes[key] = value }
        override fun putLong(key: String, value: Long) = apply { changes[key] = value }
        override fun putFloat(key: String, value: Float) = apply { changes[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { changes[key] = value }
        override fun remove(key: String) = apply { removed += key }
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean {
            if (clear) values.clear()
            removed.forEach { values.remove(it) }
            values.putAll(changes)
            return true
        }
        override fun apply() {
            commit()
        }
    }
}
