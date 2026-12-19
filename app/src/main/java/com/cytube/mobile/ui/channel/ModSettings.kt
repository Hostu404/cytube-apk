package com.cytube.mobile.ui.channel

import com.cytube.mobile.net.ChannelOptions
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cytube.mobile.net.BanEntry
import com.cytube.mobile.net.RankEntry
import com.cytube.mobile.net.Ranks

/** Which of the channel's settings a moderator has open (see ModerationSection). */
internal enum class ModDialog { OPTIONS, NOTICE, RANKS, BANS }

/**
 * The channel options sheet's moderation tools, each only where we may use
 * it (null otherwise), laid out as the sheet's own rows: the channel's
 * options, its notice, its Moderators list and ban list (each opening its
 * own window), and clearing everyone's chat (asked first). Nothing when
 * there are none.
 */
@Composable
internal fun ModerationSection(
    /** A moderator's own switches (Settings.modHat, Settings.showShadowChat);
     *  null for anyone else. */
    modHat: Boolean?,
    onModHat: (Boolean) -> Unit,
    shadowChat: Boolean?,
    onShadowChat: (Boolean) -> Unit,
    onChannelOptions: (() -> Unit)?,
    onEditNotice: (() -> Unit)?,
    onRanks: (() -> Unit)?,
    onBanList: (() -> Unit)?,
    onClearChat: (() -> Unit)?
) {
    if (modHat == null && shadowChat == null &&
        listOf(onChannelOptions, onEditNotice, onRanks, onBanList, onClearChat).all { it == null }
    ) return
    var confirmingClear by remember { mutableStateOf(false) }
    Spacer(Modifier.height(12.dp))
    Text("Moderation", style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(4.dp))
    modHat?.let { on -> OptionSwitch(Icons.Default.Palette, "Name colour on my messages", on) { onModHat(!on) } }
    shadowChat?.let { on -> OptionSwitch(Icons.Default.Visibility, "See shadow-muted chat", on) { onShadowChat(!on) } }
    onChannelOptions?.let { OptionRow(Icons.Default.Tune, "Channel options", onClick = it) }
    onEditNotice?.let { OptionRow(Icons.Default.Edit, "Notice", onClick = it) }
    onRanks?.let { OptionRow(Icons.Default.Shield, "Moderators", onClick = it) }
    onBanList?.let { OptionRow(Icons.Default.Block, "Ban list", onClick = it) }
    if (onClearChat != null) {
        OptionRow(Icons.Default.DeleteSweep, "Clear chat for everyone", opens = false) { confirmingClear = true }
        if (confirmingClear) {
            ConfirmDialog(
                "Clear the chat?", "Everyone's chat is emptied.", "Clear",
                onConfirm = { confirmingClear = false; onClearChat() },
                onDismiss = { confirmingClear = false }
            )
        }
    }
}

/** One of the sheet's rows, as its switches are laid out (icon, words), that
 *  does something when tapped: with a › when it [opens] a window of its own. */
@Composable
private fun OptionRow(icon: ImageVector, label: String, opens: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (opens) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * The website's channel options (see ChannelOptions): its general ones,
 * and for an admin its admin ones too, each as the website words it.
 * [current] is null until the server has sent them. Only what's changed
 * is sent; [onSave] says what's wrong with it, or null once it's sent.
 */
@Composable
internal fun ChannelOptionsDialog(
    current: Map<String, String>?,
    admin: Boolean,
    onSave: (Map<String, String>) -> String?,
    onDismiss: () -> Unit
) {
    // What's been changed here, over the channel's own (which can change
    // while this is open, and isn't sent back unchanged).
    val edits = remember { mutableStateMapOf<String, String>() }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Channel options") },
        text = {
            if (current == null) {
                Text("Loading…")
            } else {
                Column(
                    Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (adminGroup in listOf(false, true)) {
                        if (adminGroup && !admin) continue
                        Text(
                            if (adminGroup) "Admin" else "General",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        for (field in ChannelOptions.FIELDS.filter { it.adminOnly == adminGroup }) {
                            val value = edits[field.key] ?: current[field.key].orEmpty()
                            if (field.kind == ChannelOptions.Kind.SWITCH) {
                                val on = value == "true"
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .toggleable(value = on, role = Role.Switch) { edits[field.key] = it.toString() },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(field.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Switch(checked = on, onCheckedChange = null)
                                }
                            } else {
                                OutlinedTextField(
                                    value = value,
                                    onValueChange = { edits[field.key] = it.take(MAX_OPTION_CHARS); error = null },
                                    label = { Text(field.label) },
                                    placeholder = if (field.hint.isEmpty()) null else { { Text(field.hint) } },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = current != null && edits.any { (key, value) -> current[key] != value },
                onClick = {
                    val problem = onSave(edits.toMap())
                    if (problem == null) onDismiss() else error = problem
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** The website's notice editor: the notice's HTML, as the channel has it,
 *  saved for everyone. */
@Composable
internal fun EditNoticeDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit the notice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "HTML, as on the website. Everyone sees it as soon as it's saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_NOTICE_CHARS) },
                    minLines = 8,
                    maxLines = 14,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }, enabled = text != current) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * The website's Moderators list: who has a rank here, each changed as the
 * website allows our rank to ([Ranks]), and someone added by their account
 * name. [entries] is null until the server has sent it.
 */
@Composable
internal fun RanksDialog(
    entries: List<RankEntry>?,
    myRank: Double,
    onSetRank: (String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var adding by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Moderators") },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when {
                    entries == null -> Text("Loading…")
                    entries.isEmpty() -> Text("No one has a rank here yet.")
                    else -> entries.forEach { RankRow(it, myRank, onSetRank) }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = adding,
                    // As CyTube's names: letters, digits, _ and -, up to 20.
                    onValueChange = { adding = it.filter(::isNameChar).take(MAX_NAME) },
                    singleLine = true,
                    label = { Text("Add someone by name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (rank in listOf(Ranks.MODERATOR, Ranks.ADMIN, Ranks.OWNER)) {
                        if (!Ranks.mayGive(myRank, rank)) continue
                        TextButton(
                            enabled = adding.isNotBlank(),
                            onClick = { onSetRank(adding, rank); adding = "" }
                        ) { Text(Ranks.label(rank.toDouble())) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun RankRow(entry: RankEntry, myRank: Double, onSetRank: (String, Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                Ranks.label(entry.rank), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (Ranks.canEdit(myRank, entry.rank)) {
            Box {
                TextButton(onClick = { open = true }) { Text("Change") }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    Ranks.choices(myRank, entry.rank).forEach { choice ->
                        DropdownMenuItem(
                            text = { Text(choice.label) },
                            enabled = choice.enabled,
                            onClick = { open = false; onSetRank(entry.name, choice.rank) }
                        )
                    }
                }
            }
        }
    }
}

/** A rank for [name] (now [theirRank]), from what our rank may give. */
@Composable
internal fun RankPickerDialog(
    name: String,
    theirRank: Double,
    myRank: Double,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$name's rank") },
        text = {
            Column {
                Text(
                    "Now: ${Ranks.label(theirRank)}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Ranks.choices(myRank, theirRank).forEach { choice ->
                    TextButton(enabled = choice.enabled, onClick = { onPick(choice.rank) }) { Text(choice.label) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** The website's ban list: who's banned, by whom, and why; each can be
 *  lifted. [entries] is null until the server has sent it. */
@Composable
internal fun BanListDialog(entries: List<BanEntry>?, onUnban: (BanEntry) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ban list") },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    entries == null -> Text("Loading…")
                    entries.isEmpty() -> Text("No one is banned here.")
                    else -> entries.forEach { ban ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(ban.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    buildString {
                                        append("by ")
                                        append(ban.bannedBy.ifBlank { "someone" })
                                        // A name ban's address is "*".
                                        if (ban.ip.isNotBlank() && ban.ip != "*") append(" · ").append(ban.ip)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (ban.reason.isNotBlank()) Text(ban.reason, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { onUnban(ban) }) { Text("Unban") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

private fun isNameChar(c: Char) = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_' || c == '-'

/** CyTube's longest name. */
private const val MAX_NAME = 20

/** A long option's worth (a page title, a link). */
private const val MAX_OPTION_CHARS = 2_000

/** A long notice's worth, well past what channels write. */
private const val MAX_NOTICE_CHARS = 20_000
