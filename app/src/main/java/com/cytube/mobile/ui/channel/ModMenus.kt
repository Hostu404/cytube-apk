package com.cytube.mobile.ui.channel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cytube.mobile.net.ChannelUser
import com.cytube.mobile.net.ModPowers
import com.cytube.mobile.net.ModRequests
import com.cytube.mobile.net.NewPoll
import com.cytube.mobile.net.PersonAction
import com.cytube.mobile.net.PlaylistAction
import com.cytube.mobile.net.PlaylistItem
import com.cytube.mobile.net.Ranks

/**
 * The moderation menu by someone in the user list, as the website's menu
 * on a name: the leader for whoever may hand it out, and kick, mute and
 * ban for someone ranked below us (the server refuses the rest). Nothing
 * when there's nothing we may do to them.
 */
@Composable
internal fun PersonModButton(
    user: ChannelUser,
    isMe: Boolean,
    powers: ModPowers,
    myRank: Double,
    leader: String?,
    onModerate: (PersonAction) -> Unit,
    /** Asks first (a reason, a rank), in a window the user list keeps, so
     *  it stays if they leave meanwhile (see PersonAskDialog). */
    onAsk: (PersonAsk) -> Unit
) {
    val below = !isMe && ModPowers.outranks(myRank, user.rank)
    // A rank only for someone signed up (a guest has none to give).
    val canRank = powers.ranks && !isMe && user.rank >= Ranks.MEMBER && Ranks.canEdit(myRank, user.rank)
    if (!powers.leader && !(below && powers.people) && !canRank) return
    var open by remember { mutableStateOf(false) }
    val name = user.name
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.Gavel, contentDescription = "Moderate $name", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            // Who they are, as the website tells moderators: their other
            // names, and their address where the server sends it.
            val aliases = user.aliases.filterNot { it.equals(name, ignoreCase = true) }.take(MAX_ALIASES)
            if (aliases.isNotEmpty() || user.ip != null) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (aliases.isNotEmpty()) {
                        Text(
                            "Also known as " + aliases.joinToString(", "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    user.ip?.let {
                        Text("Address $it", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider()
            }
            if (powers.leader) {
                val leads = leader.equals(name, ignoreCase = true)
                DropdownMenuItem(
                    text = { Text(if (leads) "Take leader" else "Give leader") },
                    onClick = { open = false; onModerate(PersonAction.Leader(if (leads) "" else name)) }
                )
            }
            if (below && powers.kick) {
                DropdownMenuItem(text = { Text("Kick…") }, onClick = { open = false; onAsk(PersonAsk.Reason(name, ReasonFor.KICK)) })
            }
            if (below && powers.mute) {
                if (user.muted) {
                    DropdownMenuItem(text = { Text("Unmute") }, onClick = { open = false; onModerate(PersonAction.Unmute(name)) })
                } else {
                    DropdownMenuItem(text = { Text("Mute") }, onClick = { open = false; onModerate(PersonAction.Mute(name)) })
                    DropdownMenuItem(
                        text = { Text("Shadow mute") },
                        onClick = { open = false; onModerate(PersonAction.ShadowMute(name)) }
                    )
                }
            }
            if (below && powers.ban) {
                DropdownMenuItem(text = { Text("Ban…") }, onClick = { open = false; onAsk(PersonAsk.Reason(name, ReasonFor.BAN)) })
                DropdownMenuItem(text = { Text("IP ban…") }, onClick = { open = false; onAsk(PersonAsk.Reason(name, ReasonFor.IP_BAN)) })
            }
            if (canRank) {
                DropdownMenuItem(text = { Text("Rank…") }, onClick = { open = false; onAsk(PersonAsk.Rank(name, user.rank)) })
            }
        }
    }
}

/** What a moderator is being asked before acting on someone. */
internal sealed interface PersonAsk {
    val name: String

    data class Reason(override val name: String, val kind: ReasonFor) : PersonAsk
    data class Rank(override val name: String, val rank: Double) : PersonAsk
}

/** The window for [ask]: a reason before a kick or ban, or a rank. */
@Composable
internal fun PersonAskDialog(
    ask: PersonAsk,
    myRank: Double,
    onModerate: (PersonAction) -> Unit,
    onDismiss: () -> Unit
) {
    val name = ask.name
    when (ask) {
        is PersonAsk.Rank -> RankPickerDialog(
            name, ask.rank, myRank,
            onPick = { rank -> onDismiss(); onModerate(PersonAction.SetRank(name, rank)) },
            onDismiss = onDismiss
        )
        is PersonAsk.Reason -> ReasonDialog(
            title = when (ask.kind) {
                ReasonFor.KICK -> "Kick $name?"
                ReasonFor.BAN -> "Ban $name?"
                ReasonFor.IP_BAN -> "IP ban $name?"
            },
            text = when (ask.kind) {
                ReasonFor.KICK -> "They can come straight back."
                ReasonFor.BAN -> "Their name can't join this channel until they're unbanned."
                ReasonFor.IP_BAN -> "No one on their network can join this channel until they're unbanned."
            },
            confirm = if (ask.kind == ReasonFor.KICK) "Kick" else "Ban",
            onConfirm = { reason ->
                onDismiss()
                onModerate(
                    if (ask.kind == ReasonFor.KICK) PersonAction.Kick(name, reason)
                    else PersonAction.Ban(name, reason, byIp = ask.kind == ReasonFor.IP_BAN)
                )
            },
            onDismiss = onDismiss
        )
    }
}

internal enum class ReasonFor { KICK, BAN, IP_BAN }

/** Asks for an optional reason, as the website does before a kick or ban. */
@Composable
private fun ReasonDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(MAX_REASON) },
                    singleLine = true,
                    label = { Text("Reason (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason.trim()) }) {
                Text(confirm, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Asks before something everyone will see (clearing the playlist, say). */
@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** The playlist's own tools, by its search box: shuffle, clear, and lock
 *  or unlock, as the channel's permissions allow. */
@Composable
internal fun PlaylistModMenu(powers: ModPowers, locked: Boolean, onEdit: (PlaylistAction) -> Unit) {
    if (!powers.shuffle && !powers.clearPlaylist && !powers.lockPlaylist) return
    var open by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf<PlaylistAction?>(null) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Playlist tools")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (powers.shuffle) {
                DropdownMenuItem(text = { Text("Shuffle…") }, onClick = { open = false; confirming = PlaylistAction.Shuffle })
            }
            if (powers.clearPlaylist) {
                DropdownMenuItem(text = { Text("Clear…") }, onClick = { open = false; confirming = PlaylistAction.Clear })
            }
            if (powers.lockPlaylist) {
                DropdownMenuItem(
                    text = { Text(if (locked) "Unlock (anyone may add)" else "Lock") },
                    onClick = { open = false; onEdit(PlaylistAction.ToggleLock) }
                )
            }
        }
    }
    when (confirming) {
        PlaylistAction.Shuffle -> ConfirmDialog(
            "Shuffle the playlist?", "Every item is put in a random order, for everyone.",
            "Shuffle", onConfirm = { confirming = null; onEdit(PlaylistAction.Shuffle) }, onDismiss = { confirming = null }
        )
        PlaylistAction.Clear -> ConfirmDialog(
            "Clear the playlist?", "Every item is removed, for everyone.",
            "Clear", onConfirm = { confirming = null; onEdit(PlaylistAction.Clear) }, onDismiss = { confirming = null }
        )
        else -> Unit
    }
}

/**
 * One playlist item's tools: play it next, move it up or down one, make it
 * temporary or permanent, as the channel's permissions allow. [items] is
 * the whole playlist in order (not just what a search shows), which moves
 * are worked out from.
 */
@Composable
internal fun ItemModMenu(
    item: PlaylistItem,
    items: List<PlaylistItem>,
    currentUid: Int,
    powers: ModPowers,
    onEdit: (PlaylistAction) -> Unit
) {
    if (!powers.move && !powers.setTemp) return
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = "Tools for ${item.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (powers.move) {
                val index = items.indexOfFirst { it.uid == item.uid }
                moveTargets(items, index, currentUid).forEach { (label, afterUid) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = { open = false; onEdit(PlaylistAction.Move(item.uid, afterUid)) }
                    )
                }
            }
            if (powers.setTemp) {
                DropdownMenuItem(
                    text = { Text(if (item.temp) "Make permanent" else "Make temporary") },
                    onClick = { open = false; onEdit(PlaylistAction.SetTemp(item.uid, !item.temp)) }
                )
            }
        }
    }
}

/**
 * Where the item at [index] of [items] can move to, by what each is called:
 * after the one playing (as the website's "Queue next"), and one up or one
 * down; each as the uid it would go after, null for the top.
 */
internal fun moveTargets(items: List<PlaylistItem>, index: Int, currentUid: Int): List<Pair<String, Int?>> {
    if (index < 0) return emptyList()
    val uid = items[index].uid
    val out = ArrayList<Pair<String, Int?>>()
    val playing = items.indexOfFirst { it.uid == currentUid }
    // Not itself, nor already just after it.
    if (playing >= 0 && uid != currentUid && index != playing + 1) out += "Play next" to currentUid
    if (index > 0) out += "Move up" to (if (index >= 2) items[index - 2].uid else null)
    if (index < items.lastIndex) out += "Move down" to items[index + 1].uid
    return out
}

/**
 * The website's poll menu: a title, its options (two to start, more on
 * request), whether its results stay hidden until it closes, whether a
 * vote stays when its voter leaves, and an optional time it closes after.
 * [onOpen] hears back what went wrong, or null once it's open.
 */
@Composable
internal fun NewPollDialog(onOpen: (NewPoll, (String?) -> Unit) -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var hideResults by remember { mutableStateOf(false) }
    var keepVotes by remember { mutableStateOf(false) }
    var timeout by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val filled = options.map { it.trim() }.filter { it.isNotEmpty() }
    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        title = { Text("New poll") },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(MAX_POLL_TEXT) },
                    label = { Text("Question") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                options.forEachIndexed { i, option ->
                    OutlinedTextField(
                        value = option, onValueChange = { options[i] = it.take(MAX_POLL_TEXT) },
                        label = { Text("Option ${i + 1}") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < MAX_POLL_OPTIONS) {
                    TextButton(onClick = { options.add("") }) { Text("Add option") }
                }
                OutlinedTextField(
                    value = timeout, onValueChange = { timeout = it.take(12); error = null },
                    label = { Text("Closes after (optional)") },
                    placeholder = { Text("90 or 5:30") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CheckRow("Hide results until it closes", hideResults) { hideResults = it }
                CheckRow("Keep a vote after its voter leaves", keepVotes) { keepVotes = it }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !sending && title.isNotBlank() && filled.size >= 2,
                onClick = {
                    val seconds = try {
                        ModRequests.pollTimeout(timeout)
                    } catch (e: IllegalArgumentException) {
                        error = e.message
                        return@TextButton
                    }
                    sending = true
                    error = null
                    onOpen(NewPoll(title.trim(), filled, hideResults, keepVotes, seconds)) { problem ->
                        sending = false
                        if (problem == null) onDismiss() else error = problem
                    }
                }
            ) { Text(if (sending) "Opening…" else "Open poll") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !sending) { Text("Cancel") } }
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Other names shown for someone, at most. */
private const val MAX_ALIASES = 10

/** As long as the website lets a kick or ban reason be (its chat line). */
private const val MAX_REASON = 200

/** As long as the website lets a poll's question and options be. */
private const val MAX_POLL_TEXT = 255

private const val MAX_POLL_OPTIONS = 20
