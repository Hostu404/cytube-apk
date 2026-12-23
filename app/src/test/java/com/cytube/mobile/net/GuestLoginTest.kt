package com.cytube.mobile.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestLoginTest {
    @Test fun theOneLoginAMinuteLimitMeansWaitNotRename() {
        // Exact text from the server's user.js guestLogin.
        assertEquals(60, GuestLogin.cooldownSeconds(
            "Guest logins are restricted to one per IP address per 60 seconds."))
    }

    @Test fun otherRefusalsAreAboutTheName() {
        assertNull(GuestLogin.cooldownSeconds("That name is already in use on this channel."))
        assertNull(GuestLogin.cooldownSeconds("That username is registered."))
        assertNull(GuestLogin.cooldownSeconds(null))
    }

    @Test fun theWaitRunsFromOurLastLogin() {
        assertEquals(42, GuestLogin.secondsLeft(60, sinceOursMs = 18_400))
        assertEquals(60, GuestLogin.secondsLeft(60, sinceOursMs = 0))
        assertEquals(1, GuestLogin.secondsLeft(60, sinceOursMs = 59_999))
        // Not one of ours in that time: someone else's here, however long ago.
        assertEquals(60, GuestLogin.secondsLeft(60, sinceOursMs = null))
        assertEquals(60, GuestLogin.secondsLeft(60, sinceOursMs = 60_000))
        assertEquals(60, GuestLogin.secondsLeft(60, sinceOursMs = 5_000_000_000))
    }

    @Test fun whatCyTubeTakesInAName() {
        assertTrue("Ann_Lee-42".all(GuestLogin::isNameChar))
        for (c in " .é名!") assertFalse("$c", GuestLogin.isNameChar(c))
    }
}
