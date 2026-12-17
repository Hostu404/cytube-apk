package com.cytube.mobile.ui.channel

import com.cytube.mobile.data.CompatCookies
import com.cytube.mobile.data.staleAtStart
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatCookiesTest {
    private val cookie = "s%3Ajon%3A1800000000000%3Asalt%3Ahash%3A1.sig"

    @Test fun theLoginIsForTheWholeSiteSoTheChatConnectionGetsItToo() {
        val set = CompatCookies.forLogin("https://cytu.be", cookie)
        assertEquals(2, set.size)
        // cytu.be's socket servers are other hosts (zip.cytu.be, bigapple.cytu.be…):
        // only a Domain cookie goes there.
        assertEquals("auth=$cookie; Domain=cytu.be; Path=/; Secure; HttpOnly; SameSite=Lax", set[1])
    }

    @Test fun anOldHostOnlyCopyIsTakenAwayFirst() {
        val expire = CompatCookies.forLogin("https://cytu.be", cookie)[0]
        assertTrue(expire.startsWith("auth=;"))
        assertTrue("Max-Age=0" in expire)
        assertFalse("host-only: no Domain", "Domain=" in expire)
        assertTrue("same path as the one it replaces", "Path=/" in expire)
    }

    @Test fun takingItBackExpiresBothForms() {
        val out = CompatCookies.forLogout("https://cytu.be")
        assertEquals(2, out.size)
        for (c in out) {
            assertTrue(c, c.startsWith("auth=;"))
            assertTrue(c, "Max-Age=0" in c && "Path=/" in c)
        }
        // The host-only form older versions set, and the site-wide one
        // forLogin sets now (same name, path and domain, so it replaces it).
        assertFalse("Domain=" in out[0])
        assertTrue("Domain=cytu.be" in out[1])
        assertTrue("Domain=cytu.be" in CompatCookies.forLogin("https://cytu.be", cookie)[1])
    }

    // Read as a cookie store reads them (OkHttp's parser, which follows the
    // same cookie rules as WebView's): taking the login back has to expire a
    // cookie with the same name, domain kind, domain and path as each that
    // could be there, or WebView keeps it.
    @Test fun takingItBackHitsExactlyTheCookiesThatWereGiven() {
        val url = "https://cytu.be/r/somechannel".toHttpUrl()
        val now = System.currentTimeMillis()
        val given = CompatCookies.forLogin("https://cytu.be", cookie).map { Cookie.parse(url, it)!! }
        val taken = CompatCookies.forLogout("https://cytu.be").map { Cookie.parse(url, it)!! }

        val login = given.last()
        assertEquals(cookie, login.value)
        assertFalse("site-wide, for the chat's own hosts too", login.hostOnly)
        assertTrue("and they get it", login.matches("https://zip.cytu.be/socket.io/".toHttpUrl()))

        val siteWideOut = taken.single { !it.hostOnly }
        assertEquals(login.name, siteWideOut.name)
        assertEquals(login.domain, siteWideOut.domain)
        assertEquals(login.path, siteWideOut.path)
        assertTrue("expired", siteWideOut.expiresAt <= now)

        // The host-only kind older versions set (and forLogin clears first).
        val hostOnlyOut = taken.single { it.hostOnly }
        assertEquals("auth", hostOnlyOut.name)
        assertEquals("cytu.be", hostOnlyOut.domain)
        assertEquals("/", hostOnlyOut.path)
        assertTrue(hostOnlyOut.expiresAt <= now)
        assertEquals(given.first().hostOnly, hostOnlyOut.hostOnly)
    }

    @Test fun aLoginFromAnEarlierRunComesOutOfWebViewUnlessItsStillTheSavedOne() {
        // Not "Stay signed in": out, whatever is saved now.
        assertTrue(staleAtStart(given = true, remembered = false, savedLoginNow = false))
        assertTrue(staleAtStart(given = true, remembered = false, savedLoginNow = true))
        // Remembered, but not saved any more (a Keystore reset): out.
        assertTrue(staleAtStart(given = true, remembered = true, savedLoginNow = false))
        // Remembered and still saved: it stays.
        assertFalse(staleAtStart(given = true, remembered = true, savedLoginNow = true))
        // Nothing the app gave WebView (one the site set itself is left alone).
        assertFalse(staleAtStart(given = false, remembered = false, savedLoginNow = false))
    }
}
