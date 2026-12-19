package com.cytube.mobile.net

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Moderator tools send exactly what cytu.be's own page sends, and show
 *  only where the channel's permissions allow them. */
class ModToolsTest {
    @Test fun peopleAreModeratedWithTheWebsitesChatCommands() {
        assertEquals("/kick bob spamming", ModRequests.command(PersonAction.Kick("bob", "spamming")))
        // No reason: as the website sends it, with the space.
        assertEquals("/kick bob ", ModRequests.command(PersonAction.Kick("bob", "")))
        assertEquals("/mute bob", ModRequests.command(PersonAction.Mute("bob")))
        assertEquals("/smute bob", ModRequests.command(PersonAction.ShadowMute("bob")))
        assertEquals("/unmute bob", ModRequests.command(PersonAction.Unmute("bob")))
        assertEquals("/ban bob slurs", ModRequests.command(PersonAction.Ban("bob", "slurs", byIp = false)))
        assertEquals("/ipban bob slurs", ModRequests.command(PersonAction.Ban("bob", "slurs", byIp = true)))
        assertNull(ModRequests.command(PersonAction.Leader("bob")))
        assertEquals("/clear", ModRequests.CLEAR_CHAT)
    }

    @Test fun leaderMovesAndTempAreTheWebsitesEvents() {
        assertEquals("""{"name":"bob"}""", ModRequests.assignLeader("bob").toString())
        assertEquals("""{"name":""}""", ModRequests.assignLeader("").toString())
        assertEquals(JSONObject("""{"from":5,"after":9}""").toString(), ModRequests.move(5, 9).toString())
        assertEquals(JSONObject("""{"from":5,"after":"prepend"}""").toString(), ModRequests.move(5, null).toString())
        assertEquals(JSONObject("""{"uid":5,"temp":true}""").toString(), ModRequests.setTemp(5, true).toString())
    }

    @Test fun aNewPollIsTheWebsitesToo() {
        val open = ModRequests.newPoll(NewPoll("Best?", listOf("A", "B"), hideResults = true, keepVotes = false, timeoutSeconds = 90))
        assertEquals("Best?", open.getString("title"))
        assertEquals(listOf("A", "B"), (0 until open.getJSONArray("opts").length()).map { open.getJSONArray("opts").getString(it) })
        assertTrue(open.getBoolean("obscured"))
        assertFalse(open.getBoolean("retainVotes"))
        assertEquals(90, open.getInt("timeout"))
        // No timeout: none sent, as the website leaves it out.
        assertFalse(ModRequests.newPoll(NewPoll("Best?", listOf("A", "B"))).has("timeout"))
    }

    @Test fun aPollTimeoutIsReadAsTheWebsiteReadsIt() {
        assertEquals(90, ModRequests.pollTimeout("90"))
        assertEquals(330, ModRequests.pollTimeout(" 5:30 "))
        assertEquals(3723, ModRequests.pollTimeout("1:02:03"))
        assertNull(ModRequests.pollTimeout(""))
        for (bad in listOf("abc", "1:2:3:4", "-5", "5:", "1.5")) {
            assertTrue(bad, runCatching { ModRequests.pollTimeout(bad) }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun theServersReplyToANewPoll() {
        assertEquals("Poll title too long", ModRequests.replyError(JSONObject("""{"error":{"message":"Poll title too long"}}""")))
        assertNull(ModRequests.replyError(JSONObject("{}")))
        assertNull(ModRequests.replyError(null))
    }

    private val perms = Permissions(JSONObject("""{
        "kick": 1.5, "mute": 1.5, "ban": 2, "leaderctl": 2, "chatclear": 2, "pollctl": 1.5,
        "playlistmove": 1.5, "oplaylistmove": 0, "settemp": 2, "playlistshuffle": 2,
        "playlistclear": 2, "playlistlock": 2
    }"""))

    @Test fun toolsShowAsTheChannelsPermissionsAllow() {
        val mod = ModPowers.of(perms, 2.0, playlistOpen = false)
        assertEquals(ModPowers(true, true, true, true, true, true, true, true, true, true, true, options = true), mod)
        val half = ModPowers.of(perms, 1.5, playlistOpen = false)
        assertTrue(half.kick && half.mute && half.move && half.polls)
        assertFalse(half.ban || half.leader || half.clearChat || half.setTemp || half.shuffle || half.lockPlaylist)
        // A guest: nothing, but moving while the playlist is open (as the
        // website's hasPermission lets "oplaylistmove" do).
        assertEquals(ModPowers.NONE, ModPowers.of(perms, 0.0, playlistOpen = false))
        assertEquals(ModPowers(move = true), ModPowers.of(perms, 0.0, playlistOpen = true))
        assertEquals(ModPowers.NONE, ModPowers.of(null, 4.0, playlistOpen = true))
    }

    @Test fun onlySomeoneRankedLowerCanBeKickedMutedOrBanned() {
        assertTrue(ModPowers.outranks(3.0, 2.0))
        assertFalse(ModPowers.outranks(2.0, 2.0))
        assertFalse(ModPowers.outranks(2.0, 3.0))
    }

    @Test fun mutedAndTemporaryAreRead() {
        assertTrue(ChannelUser.from(JSONObject("""{"name":"bob","rank":1,"meta":{"muted":true}}""")).muted)
        assertTrue(ChannelUser.from(JSONObject("""{"name":"bob","rank":1,"meta":{"smuted":true}}""")).muted)
        assertFalse(ChannelUser.from(JSONObject("""{"name":"bob","rank":1,"meta":{}}""")).muted)
        val item = """{"uid":3,"temp":true,"media":{"title":"x","type":"yt","id":"abc"}}"""
        assertTrue(PlaylistItem.from(JSONObject(item)).temp)
        assertFalse(PlaylistItem.from(JSONObject(item.replace("true", "false"))).temp)
    }

    @Test fun ranksAreGivenAsTheWebsiteAllows() {
        // An admin changing a moderator: down to member, nothing up to or
        // past their own rank.
        assertTrue(Ranks.canEdit(3.0, 2.0))
        assertEquals(
            listOf(true, false, false, false, false),
            Ranks.choices(3.0, 2.0).map { it.enabled }
        )
        // An owner may change another owner, to anything below owner.
        assertTrue(Ranks.canEdit(4.0, 4.0))
        assertEquals(listOf(true, true, true, false, false), Ranks.choices(4.0, 4.0).map { it.enabled })
        // An admin can't touch another admin, or anyone above.
        assertFalse(Ranks.canEdit(3.0, 3.0))
        assertFalse(Ranks.canEdit(3.0, 4.0))
        assertTrue(Ranks.mayGive(4.0, Ranks.OWNER))
        assertFalse(Ranks.mayGive(3.0, Ranks.ADMIN))
        assertEquals(listOf(1, 2, 3, 4, 5), Ranks.choices(5.0, 1.0).map { it.rank })
        assertEquals("Moderator", Ranks.label(2.0))
        assertEquals("Site admin", Ranks.label(255.0))
    }

    @Test fun stageTwoToolsShowForTheRightRanks() {
        val perms = Permissions(JSONObject("""{"motdedit": 3, "ban": 2}"""))
        assertTrue(ModPowers.of(perms, 3.0, playlistOpen = false).let { it.motd && it.ranks && it.ban })
        assertFalse(ModPowers.of(perms, 2.0, playlistOpen = false).let { it.motd || it.ranks })
    }

    @Test fun ranksBansAndTheNoticeAreTheWebsitesEvents() {
        assertEquals(JSONObject("""{"name":"bob","rank":2}""").toString(), ModRequests.setRank("bob", 2).toString())
        assertEquals(JSONObject("""{"id":7,"name":"bob"}""").toString(), ModRequests.unban(7, "bob").toString())
        assertEquals(JSONObject("""{"motd":"<b>hi</b>"}""").toString(), ModRequests.setMotd("<b>hi</b>").toString())
        assertNull(ModRequests.command(PersonAction.SetRank("bob", 2)))
    }

    @Test fun theListsAreRead() {
        val ranks = RankEntry.listFrom(org.json.JSONArray("""[{"name":"ann","rank":3},{"name":"","rank":2},{"name":"bob","rank":2}]"""))
        assertEquals(listOf(RankEntry("ann", 3.0), RankEntry("bob", 2.0)), ranks)
        val bans = BanEntry.listFrom(org.json.JSONArray(
            """[{"id":7,"ip":"*","name":"bob","reason":"spam","bannedby":"ann"},{"name":"noid"}]"""
        ))
        assertEquals(listOf(BanEntry(7, "bob", "*", "spam", "ann")), bans)
    }

    @Test fun aModeratorsNameColourGoesAsTheWebsiteSendsIt() {
        assertEquals("hi" to null, ModRequests.withModHat("hi", 1.0, modHat = true))
        assertEquals("hi" to null, ModRequests.withModHat("hi", 2.0, modHat = false))
        assertEquals("hi" to 2, ModRequests.withModHat("hi", 2.0, modHat = true))
        // "/m " for one message, hat or not.
        assertEquals("hi" to 3, ModRequests.withModHat("/m hi", 3.0, modHat = false))
        assertEquals("/m hi" to null, ModRequests.withModHat("/m hi", 0.0, modHat = true))
    }

    @Test fun optionsShowForModeratorsAndTheAdminOnesForAdmins() {
        val perms = Permissions(JSONObject("{}"))
        assertTrue(ModPowers.of(perms, 2.0, playlistOpen = false).let { it.options && !it.adminOptions })
        assertTrue(ModPowers.of(perms, 3.0, playlistOpen = false).let { it.options && it.adminOptions })
        assertFalse(ModPowers.of(perms, 1.0, playlistOpen = false).options)
    }

    @Test fun aliasesAndAddressAreRead() {
        val user = ChannelUser.from(JSONObject("""{"name":"bob","rank":1,"meta":{"aliases":["bob","bobby"],"ip":"1.2.x.x"}}"""))
        assertEquals(listOf("bob", "bobby"), user.aliases)
        assertEquals("1.2.x.x", user.ip)
        val plain = ChannelUser.from(JSONObject("""{"name":"bob","rank":1,"meta":{}}"""))
        assertEquals(emptyList<String>(), plain.aliases)
        assertNull(plain.ip)
    }

    @Test fun anIpBanReasonIsNeverReadAsARange() {
        // The server reads a first word "range" or "wrange" as a range ban.
        assertEquals("/ipban troll \"range of alts\"", ModRequests.ipBan("troll", "range of alts"))
        assertEquals("/ipban troll \"wrange\"", ModRequests.ipBan("troll", "wrange"))
        assertEquals("/ipban troll ranged spam", ModRequests.ipBan("troll", "ranged spam"))
        assertEquals("/ipban troll ", ModRequests.ipBan("troll", ""))
    }
}
