package com.cytube.mobile.ui.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.cytube.mobile.data.CompatMode
import com.cytube.mobile.data.Settings
import com.cytube.mobile.data.SettingsStore
import com.cytube.mobile.data.ThemeMode
import com.cytube.mobile.ui.channel.openInBrowser
import com.cytube.mobile.ui.defaultSyncAccuracy
import com.cytube.mobile.ui.isTvDevice
import com.cytube.mobile.ui.theme.CyTubePageTheme
import com.cytube.mobile.ui.theme.Ma
import com.cytube.mobile.ui.theme.MaSectionLabel
import com.cytube.mobile.ui.theme.MaTopBar
import com.cytube.mobile.ui.theme.maFaint
import androidx.compose.foundation.background
import com.cytube.mobile.ui.theme.maPageColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.cytube.mobile.data.HYBRID_CHAT_OPACITY_RANGE
import com.cytube.mobile.data.HYBRID_CHAT_TEXT_SIZE_RANGE
import com.cytube.mobile.data.LIGHTS_DOWN_DIM_RANGE
import com.cytube.mobile.data.NICO_EMOTE_OPACITY_RANGE
import com.cytube.mobile.data.NICO_SPEED_RANGE
import com.cytube.mobile.BuildConfig
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    /** The purple guy's switch (Developer mode, at the bottom; see DevMode) has
     *  just been turned on, or Developer mode found: he swings in (see
     *  PurpleGuyState.switchedOn). */
    onPurpleGuyOn: () -> Unit = {}
) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    val scope = rememberCoroutineScope()
    // Every other setting works the same on TV as on phone; these are the
    // explicit exceptions, hidden here: Appearance (the TV screens keep
    // their own dark palette — see MainActivity — and Prince is
    // phone only), PiP (no home-screen window to float into), grouped chat
    // messages, the ignored users list and the Support links.
    val isTv = remember { isTvDevice(context) }
    var settings by remember { mutableStateOf(Settings(syncAccuracy = defaultSyncAccuracy(context))) }

    LaunchedEffect(Unit) { store.settings.collect { settings = it } }
    var ignoredUsers by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(Unit) { store.ignoredUsers.collect { ignoredUsers = it.sortedBy { n -> n.lowercase() } } }

    // The same quiet page as home (see Ma.kt): paper and ink on light, with
    // its grain; pure black on dark.
    CyTubePageTheme {
    Scaffold(
        modifier = Modifier.fillMaxSize().background(maPageColor()),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = { MaTopBar("Settings", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
        ) {
            if (!isTv) {
                MaSectionLabel("Appearance")

                // Drives CyTubeSettingsTheme for home, this screen and the
                // account screen (see MainActivity) — System default just
                // follows the phone's own light/dark setting.
                ThemeMode.entries.forEach { mode ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = RadioStart, end = Ma.MarginEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.themeMode == mode,
                            onClick = { scope.launch { store.setThemeMode(mode) } }
                        )
                        Text(
                            when (mode) {
                                ThemeMode.SYSTEM -> "System default"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.DARK -> "Dark"
                            }
                        )
                    }
                }

                // Prince in the home search bar (see Prince), on whichever
                // theme is picked above.
                SwitchRow(title = "cot", checked = settings.cot) {
                    scope.launch { store.setCot(it) }
                }

                SwitchRow(
                    title = "Channel backgrounds",
                    subtitle = "Shows a channel's own background picture behind the top of its page.",
                    checked = settings.channelBackgrounds
                ) { scope.launch { store.setChannelBackgrounds(it) } }
            }

            MaSectionLabel("Playback")

            SwitchRow(
                title = "Stay in sync",
                subtitle = "Follow the channel's clock. Turn off to watch at your own pace.",
                checked = settings.syncEnabled
            ) { scope.launch { store.setSync(it) } }

            SliderRow(
                label = { "Sync tolerance: ${it.roundToInt()}s" },
                subtitle = "How far the player may drift before it's corrected — by briefly " +
                    "speeding up or slowing down, or a seek if it's far out. Lower is " +
                    "tighter but corrects more often on a slow connection.",
                value = settings.syncAccuracy.toFloat(),
                range = 1f..10f,
                steps = 8
            ) { scope.launch { store.setAccuracy(it.toDouble()) } }

            SwitchRow(
                title = "YouTube in the app's player",
                subtitle = if (isTv) {
                    "Play YouTube videos in the app's own player, without YouTube's ads. " +
                        "Turn off to use YouTube's player, with its captions."
                } else {
                    "Play YouTube videos in the app's own player: alongside music from other " +
                        "apps, in picture-in-picture and without YouTube's ads. Turn off to use " +
                        "YouTube's player, with its captions."
                },
                checked = settings.youTubeNative
            ) { scope.launch { store.setYouTubeNative(it) } }

            if (!isTv) {
                SwitchRow(
                    title = "Picture-in-picture",
                    subtitle = "Keep the video playing in a small floating window when " +
                        "you leave the app. Off by default — turn it on to try it out.",
                    checked = settings.pipEnabled
                ) { scope.launch { store.setPip(it) } }
            }

            MaSectionLabel("Compatibility")

            Text(
                "Default mode for channels you have not set individually.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = Ma.MarginStart, end = Ma.MarginEnd, bottom = 8.dp)
            )
            CompatMode.entries.forEach { mode ->
                Row(
                    Modifier.fillMaxWidth().padding(start = RadioStart, end = Ma.MarginEnd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = settings.compatMode == mode,
                        onClick = { scope.launch { store.setCompat(mode) } }
                    )
                    Text(mode.name.lowercase().replaceFirstChar { it.uppercase() })
                }
            }

            MaSectionLabel("Chat")

            SwitchRow(
                title = "Show emotes",
                subtitle = "Render channel emotes inline instead of their names.",
                checked = settings.showEmotes
            ) { scope.launch { store.setEmotes(it) } }

            // Need emotes shown at all, so they're only offered while they
            // are. One or the other: turning either on turns the other off
            // (SettingsStore), as in CyTube Plus.
            if (settings.showEmotes) {
                SwitchRow(
                    title = "Nico chat: emotes only",
                    subtitle = "Comments flying over the video show just their emotes. " +
                        "Messages without any don't fly.",
                    checked = settings.nicoEmotesOnly
                ) { scope.launch { store.setNicoEmotesOnly(it) } }
                SwitchRow(
                    title = "Nico chat: text only",
                    subtitle = "Comments flying over the video show just their text. " +
                        "Messages that are only emotes don't fly.",
                    checked = settings.nicoTextOnly
                ) { scope.launch { store.setNicoTextOnly(it) } }
            }

            SliderRow(
                label = { "Nico speed: ${java.math.BigDecimal(it.toDouble()).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()}×" },
                value = settings.nicoSpeed,
                range = NICO_SPEED_RANGE,
                steps = 5                                          // 0.5, 0.75 … 2
            ) { scope.launch { store.setNicoSpeed(it) } }

            // How see-through the flying emotes are. Greyed out with text
            // only on, which flies none.
            if (settings.showEmotes) {
                SliderRow(
                    label = { "Nico emote opacity: ${(it * 100).roundToInt()}%" },
                    value = settings.nicoEmoteOpacity,
                    range = NICO_EMOTE_OPACITY_RANGE,
                    steps = 17,                                    // 10%, 15% … 100%
                    enabled = !settings.nicoTextOnly
                ) { scope.launch { store.setNicoEmoteOpacity(it) } }
            }

            // Hybrid chat: on a phone, turned on in a channel (the chat button's
            // Hybrid, in its top bar), in fullscreen; on TV, from here, for
            // every channel, its own settings showing once it's on.
            if (isTv) {
                SwitchRow(
                    title = "Hybrid chat",
                    subtitle = "Chat down one side of the video, while in sync. ↓ to write a message, Back to hide it.",
                    checked = settings.hybridChatTv
                ) { scope.launch { store.setHybridChatTv(it) } }
            }
            if (!isTv || settings.hybridChatTv) {
                HybridChatSideRow(right = settings.hybridChatRight) {
                    scope.launch { store.setHybridChatRight(it) }
                }
                SliderRow(
                    label = { "Hybrid chat opacity: ${(it * 100).roundToInt()}%" },
                    value = settings.hybridChatOpacity,
                    range = HYBRID_CHAT_OPACITY_RANGE,
                    steps = 15                                     // 20%, 25% … 100%
                ) { scope.launch { store.setHybridChatOpacity(it) } }
                SliderRow(
                    label = {
                        val percent = (it * 100).roundToInt()
                        if (percent == 100) "Hybrid chat text size: Normal" else "Hybrid chat text size: $percent%"
                    },
                    value = settings.hybridChatTextSize,
                    range = HYBRID_CHAT_TEXT_SIZE_RANGE,
                    steps = 11                                     // 80%, 90% … 200%
                ) { scope.launch { store.setHybridChatTextSize(it) } }
                SwitchRow(
                    title = "Fade old messages",
                    // TV's hybrid chat isn't scrolled.
                    subtitle = if (isTv) {
                        "Hybrid chat: each message fades 15 seconds after it comes in."
                    } else {
                        "Hybrid chat: each message fades 15 seconds after it comes in. Scroll the chat to bring them back."
                    },
                    checked = settings.hybridChatDims
                ) { scope.launch { store.setHybridChatDims(it) } }
            }

            // Lights down is phone only.
            if (!isTv) {
                SliderRow(
                    label = { "Lights down: ${(it * 100).roundToInt()}% dark" },
                    value = settings.lightsDownDim,
                    range = LIGHTS_DOWN_DIM_RANGE,
                    steps = 9                                      // 50%, 55% … 100%
                ) { scope.launch { store.setLightsDownDim(it) } }
            }

            if (!isTv) {
                SwitchRow(
                    title = "Group messages",
                    subtitle = "Groups each user's chat messages together under their name.",
                    checked = settings.groupChat
                ) { scope.launch { store.setGroupChat(it) } }
                SwitchRow(
                    title = "Message recall",
                    subtitle = "An up arrow in the empty message box brings back the last four messages you sent there.",
                    checked = settings.messageRecall
                ) { scope.launch { store.setMessageRecall(it) } }
            }

            if (!isTv) {
                MaSectionLabel("Ignored users")

                // Ignoring happens from a channel's user list; this is where
                // someone who's no longer in any channel can be let back in.
                Text(
                    if (ignoredUsers.isEmpty()) "Nobody yet."
                    else "Their chat and private messages are hidden, in every channel. " +
                        "Only you can tell.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Ma.MarginStart, end = Ma.MarginEnd, bottom = 8.dp)
                )
                ignoredUsers.forEach { name ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = Ma.MarginStart, end = Ma.MarginEndBeforeButton),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        TextButton(onClick = { scope.launch { store.setIgnored(name, false) } }) {
                            Text("Unignore")
                        }
                    }
                }
            }

            // Phone only: on TV, leaving for a browser closes the app (see
            // MainActivity.onStop), so these would only shut it.
            if (!isTv) {
                MaSectionLabel("Support")

                // Plain rows that open the browser, not boxed buttons.
                LinkRow("Buy Hostu a dunkaccino! ❤️") { openInBrowser(context, "https://ko-fi.com/hostu") }
                LinkRow("View source on GitHub") { openInBrowser(context, "https://github.com/Hostu404/cytube-apk") }

                // Last, the app's version (whatever it is: a nightly says so),
                // and Developer mode hidden in it (see DevMode): tapped three
                // times, it's Developer mode from then on, the purple guy's
                // switch, on: red and locked, held to turn him off (see
                // DeveloperModeSwitch).
                if (settings.devMode) {
                    DeveloperModeSwitchRow(
                        title = DEV_MODE_NAME,
                        on = settings.purpleGuy,
                        onTurnOn = {
                            onPurpleGuyOn()
                            scope.launch { store.setPurpleGuy(true) }
                        },
                        onTurnOff = { scope.launch { store.setPurpleGuy(false) } }
                    )
                } else {
                    val taps = remember { DevModeTaps() }
                    val toast = remember { mutableStateOf<Toast?>(null) }
                    VersionRow(BuildConfig.VERSION_NAME) {
                        fun say(message: String) {
                            toast.value?.cancel()
                            toast.value = Toast.makeText(context, message, Toast.LENGTH_SHORT).also { it.show() }
                        }
                        // Found already: it's Developer mode as soon as that's saved.
                        if (taps.found) {
                            say(DEV_MODE_ALREADY)
                            return@VersionRow
                        }
                        val left = taps.tap()
                        say(devModeMessage(left))
                        if (left == 0) {
                            onPurpleGuyOn()
                            scope.launch { store.findDevMode() }
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
    }
}

/** Start padding for a radio row: the page's 32dp margin, less the 14dp
 *  a RadioButton's touch area leaves around its circle. */
private val RadioStart = 18.dp

/** Hybrid chat's side of the screen, Left or Right, on one line ([right]:
 *  the right's picked). Each choice is its radio button and its name, the
 *  whole of it tapped to pick it. */
@Composable
private fun HybridChatSideRow(right: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectableGroup()
            // The choices' own padding (SideChoice) makes up the end margin.
            .padding(start = Ma.MarginStart, end = Ma.MarginEnd - 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Hybrid chat side", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        SideChoice("Left", selected = !right) { onChange(false) }
        SideChoice("Right", selected = right) { onChange(true) }
    }
}

@Composable
private fun SideChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A row that opens a link: the text, and a small grey arrow on the right. */
@Composable
private fun LinkRow(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = Ma.MarginStart, end = Ma.MarginEnd, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = maFaint(),
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * A setting picked on a slider, its value in its [label]. The handle and the label follow the
 * finger, and it's saved ([onChange]) once it's let go, not at every step on the way; or, however it
 * was moved (TalkBack's adjustments aren't "let go" of), once it's been still a moment. On TV the
 * remote's Left and Right change it (saved as each press is let go); Up and Down move on: Material3's
 * Slider would take Up and Down too, and a D-pad could never leave it.
 */
@Composable
private fun SliderRow(
    label: (Float) -> String,
    subtitle: String? = null,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    /** False greys it out and leaves it be (it isn't focused or moved):
     *  the slider greys itself, its text is faded here. */
    enabled: Boolean = true,
    onChange: (Float) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var shown by remember(value) { mutableFloatStateOf(value) }
    val save by rememberUpdatedState(onChange)
    LaunchedEffect(shown) {
        if (shown == value) return@LaunchedEffect
        delay(SLIDER_SAVE_AFTER_MS.milliseconds)
        save(shown)
    }
    val textAlpha = Modifier.alpha(if (enabled) 1f else DISABLED_ALPHA)
    Column(Modifier.padding(start = Ma.MarginStart, end = Ma.MarginEnd, top = 8.dp, bottom = 8.dp)) {
        Text(label(shown), style = MaterialTheme.typography.bodyLarge, modifier = textAlpha)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = textAlpha)
        }
        Slider(
            enabled = enabled,
            modifier = Modifier.onPreviewKeyEvent { event ->
                when (event.key) {
                    Key.DirectionUp, Key.DirectionDown -> {
                        if (event.type == KeyEventType.KeyDown) {
                            focusManager.moveFocus(if (event.key == Key.DirectionUp) FocusDirection.Up else FocusDirection.Down)
                        }
                        true
                    }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (event.type == KeyEventType.KeyUp) onChange(shown)
                        false
                    }
                    else -> false
                }
            },
            value = shown,
            onValueChange = { shown = it },
            onValueChangeFinished = { onChange(shown) },
            valueRange = range,
            steps = steps
        )
    }
}

/** How long a slider's been still before it's saved anyway (see SliderRow). */
private const val SLIDER_SAVE_AFTER_MS = 400L

/** A greyed-out row's text, as Material greys out what can't be used. */
private const val DISABLED_ALPHA = 0.38f

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = Ma.MarginStart, end = Ma.MarginEnd, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
