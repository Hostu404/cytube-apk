package com.cytube.mobile.net

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The channel's options, shown and sent as the website's settings do. */
class ChannelOptionsTest {
    private val opts = JSONObject("""{
        "allow_voteskip": true, "voteskip_ratio": 0.5, "allow_dupes": false, "maxlength": 5400,
        "playlist_max_duration_per_user": 0, "afk_timeout": 600, "enable_link_regex": true,
        "chat_antiflood": true, "chat_antiflood_params": {"burst": 4, "sustained": 1},
        "new_user_chat_delay": 90, "new_user_chat_link_delay": 0, "pagetitle": "My channel",
        "password": false, "externalcss": "", "externaljs": "", "show_public": true
    }""")
    private val before = ChannelOptions.valuesFrom(opts)

    @Test fun eachFieldShowsAsTheWebsiteShowsIt() {
        assertEquals("true", before["allow_voteskip"])
        assertEquals("0.5", before["voteskip_ratio"])
        assertEquals("01:30:00", before["maxlength"])
        assertEquals("00:00", before["playlist_max_duration_per_user"])
        assertEquals("01:30", before["new_user_chat_delay"])
        assertEquals("600", before["afk_timeout"])
        assertEquals("4", before["chat_antiflood_burst"])
        assertEquals("1", before["chat_antiflood_sustained"])
        assertEquals("My channel", before["pagetitle"])
        // No password: blank, not "false".
        assertEquals("", before["password"])
        assertEquals("false", before["torbanned"])
    }

    @Test fun onlyWhatChangedIsSentAsTheWebsiteSendsIt() {
        val sent = ChannelOptions.changes(before, before + mapOf(
            "allow_voteskip" to "false", "voteskip_ratio" to "0.6", "maxlength" to "2:00:00",
            "new_user_chat_delay" to "10:00", "pagetitle" to "My channel"
        )).map { it.toString() }
        assertEquals(
            listOf(
                JSONObject().put("allow_voteskip", false), JSONObject().put("voteskip_ratio", "0.6"),
                JSONObject().put("maxlength", "2:00:00"), JSONObject().put("new_user_chat_delay", 600)
            ).map { it.toString() },
            sent
        )
    }

    @Test fun theAntifloodNumbersGoTogether() {
        val sent = ChannelOptions.changes(before, before + ("chat_antiflood_sustained" to "2")).single()
        val params = sent.getJSONObject("chat_antiflood_params")
        assertEquals("4", params.getString("burst"))
        assertEquals("2", params.getString("sustained"))
    }

    @Test fun aTimeThatCantBeReadIsSaid() {
        val error = runCatching { ChannelOptions.changes(before, before + ("new_user_chat_delay" to "soon")) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException && error.message!!.startsWith("Delay before new accounts can chat"))
    }

    @Test fun nothingChangedNothingSent() {
        assertTrue(ChannelOptions.changes(before, before).isEmpty())
    }
}
