package com.cytube.mobile.ui.channel

import androidx.compose.runtime.withFrameNanos
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.outlined.Lightbulb as LightbulbOutlined
import androidx.compose.material.icons.outlined.StarBorder
import com.cytube.mobile.net.ChannelUser
import com.cytube.mobile.net.ChatMessage
import com.cytube.mobile.net.EmoteSet
import com.cytube.mobile.net.Ranks
import com.cytube.mobile.net.MediaFrame
import com.cytube.mobile.net.NameColors
import com.cytube.mobile.net.NameFlairs
import com.cytube.mobile.net.PlaylistItem
import com.cytube.mobile.player.SubtitleOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import coil.compose.rememberAsyncImagePainter
import coil.compose.AsyncImagePainter
import coil.decode.BitmapFactoryDecoder
import coil.request.ImageRequest
import androidx.compose.animation.core.snap
import coil.decode.DataSource
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlin.math.ceil
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.clipToBounds
import android.graphics.drawable.BitmapDrawable
import coil.size.Precision
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cytube.mobile.data.CompatMode
import com.cytube.mobile.data.WebViewLogin
import com.cytube.mobile.di.Graph
import com.cytube.mobile.net.ChannelBackground
import com.cytube.mobile.net.MediaTypes
import com.cytube.mobile.ui.isTvDevice
import com.cytube.mobile.ui.theme.CyTubeChannelTheme
import com.cytube.mobile.ui.theme.ChannelTopBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.os.SystemClock
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import kotlin.time.Duration.Companion.milliseconds

private enum class Panel { PLAYLIST, USERS, POLL }

/** How long the play/pause/fullscreen overlay controls stay on screen before
 *  fading out, both in fullscreen and windowed playback — reused by both
 *  auto-hide LaunchedEffects below, AND by ExoSurface's own PlayerView
 *  (see PlayerSurface.kt) so its native scrubber/controller overlay hides on
 *  the same schedule as this screen's own icons rather than lingering on
 *  Media3's separate 3s default. Not private, so PlayerSurface.kt (same
 *  package) can share it directly instead of duplicating the number, which
 *  would let the two drift out of step. Short on purpose: longer read as
 *  sluggish, the controls still sitting there well after playback had
 *  started. */
internal const val CONTROLS_AUTO_HIDE_MS = 1_000L

/** TV's hybrid chat, clear of the screen's edges, which some sets crop. */
private val TV_HYBRID_EDGE_H = 32.dp
private val TV_HYBRID_EDGE_V = 16.dp

/** How dark lights down makes everything around the video (black at this
 *  opacity), how long the fades take (going down, coming up), and how long
 *  a tap around the video brings the lights up for. */
private const val LIGHTS_DOWN_MS = 350
private const val LIGHTS_UP_MS = 220
/** A touch around the video: how much of the dark it lifts, and its fades
 *  up and back down, sine-shaped (gentler at both ends). */
private const val LIGHTS_PEEK_LIFT = 0.5f
private const val LIGHTS_PEEK_UP_MS = 450
private const val LIGHTS_PEEK_DOWN_MS = 600
private val LIGHTS_PEEK_EASING = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)
private const val LIGHTS_PEEK_MS = 4_000L

/**
 * What the hosting Activity needs to drive Picture-in-Picture for whatever
 * ChannelScreen currently has on screen. Reported fresh on every
 * recomposition via ChannelScreen's `onPlaybackHostChange`, and cleared
 * (null) when the screen leaves composition entirely.
 *
 * Leaving the app without entering PiP doesn't pause anything: playback
 * carries on in the background for as long as Android lets the app run.
 */
data class PlaybackHost(
    val pipEnabled: Boolean,
    /** False for anything PiP doesn't make sense for — Compatibility View
     *  (a whole web page, not a video) or no media loaded yet. */
    val canPip: Boolean,
    val isPlaying: Boolean,
    val onTogglePlayPause: () -> Unit,
    /** The PiP window went away: closed by the user (true), or expanded
     *  back into the app (false). */
    val onPipLeft: (closed: Boolean) -> Unit
)

/**
 * The view model's functions that ChannelScreen hands down to what it shows,
 * each made once per view model (it's remembered with it). A fresh function
 * reference on every recomposition counted as a new argument wherever it was
 * passed, so the player area, chat and the rest couldn't skip.
 */
private class ChannelActions(vm: ChannelViewModel) {
    val sendChat = vm::sendChat
    val jumpTo = vm::jumpTo
    val deleteItem = vm::deleteItem
    val attachPlayer = vm::attachPlayer
    val planStart = vm::plannedStart
    val playbackFailed = vm::reportPlaybackFailure
    /** Personal (unsynced) playlist browsing: see ChannelViewModel.pickPersonal
     *  for why it exists, and what it does and doesn't touch. */
    val personalPick = vm::pickPersonal
    val syncChange = vm::setSyncEnabled
    val playbackEnded = vm::onPlaybackEnded
    val playbackStall = vm::onPlaybackStall
    val queueLink = vm::queueLink
    val startPm = vm::startPm
    val toggleIgnore = vm::toggleIgnore
    val cancelPm = vm::cancelPm
    /** Play/pause from the picture-in-picture window (see PlaybackHost). */
    val togglePlayPause = vm::togglePlaybackFromPip
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelScreen(
    channel: String,
    onBack: () -> Unit,
    isInPictureInPicture: Boolean = false,
    onPlaybackHostChange: (PlaybackHost?) -> Unit = {},
    vm: ChannelViewModel = viewModel()
) {
    // The channel's state in two parts. Chat changes many times a second in
    // a busy channel, and most of this screen doesn't show it: [state] is
    // everything but the chat, so a new message doesn't run this whole screen
    // again (the top bar, the panel bar, all round the player) — only the
    // places that show chat, which read [messages] (inside WithMessages) and
    // [unreadPm] themselves.
    val uiState = vm.state.collectAsStateWithLifecycle()
    val state by remember(uiState) { derivedStateOf(structuralEqualityPolicy()) { uiState.value.withoutChat() } }
    val messages = remember(uiState) { derivedStateOf(referentialEqualityPolicy()) { uiState.value.messages } }
    val unreadPm by remember(uiState) { derivedStateOf(structuralEqualityPolicy()) { uiState.value.unreadPm } }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val activity = context as? Activity
    val isTv = remember { isTvDevice(context) }

    LaunchedEffect(Unit) {
        focusManager.clearFocus()
    }

    var fullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    // The channel's picture now showing behind the top of the phone layout
    // (see ChannelBackdrop), once it has loaded; null while there's none.
    var backdropShown by remember { mutableStateOf<String?>(null) }

    // The one on/off switch for the Niconico overlay, shared by both the
    // fullscreen and windowed player below — neither owns it, so toggling
    // fullscreen never itself turns the overlay on or off. `nekoState` is
    // its remembered comment state, recreated only when this actually flips
    // (a genuine new on-cycle); a fullscreen toggle while already on reuses
    // the same instance across both call sites instead of resetting it, so
    // it doesn't replay the catch-up burst just because the player swapped
    // from windowed to fullscreen chrome or back. See NekoOverlayState.
    var chatOverlayOn by remember { mutableStateOf(false) }
    val nekoState = remember(chatOverlayOn) { NekoOverlayState() }
    // Hybrid chat's on/off (see HybridChatLayer), for this visit as the Nico
    // overlay's is: it's off each time a channel opens, and takes effect in
    // fullscreen. Never on together with the Nico overlay (they don't work
    // together): the two are modes of the top bar's one chat button (Off,
    // Nico, Hybrid), so turning either on turns the other off.
    var hybridChatOn by remember { mutableStateOf(false) }
    // The one of the two last on: its shape marks the chat button while
    // neither is (see the top bar).
    var lastChatModeHybrid by remember { mutableStateOf(false) }
    var openPanel by remember { mutableStateOf<Panel?>(null) }
    var showModeSheet by remember { mutableStateOf(false) }
    // Lights down: everything around the windowed video dimmed, as dark as
    // Settings says (Settings.lightsDownDim). For this visit only: the next
    // channel opens with the lights up.
    var lightsDown by rememberSaveable { mutableStateOf(false) }
    var passwordDraft by remember { mutableStateOf("") }
    // The chat's message box, the one for every layout below that has one.
    val chatBox = remember { ChatBoxState() }

    LaunchedEffect(channel) { vm.start(channel) }

    // Standard keep-screen-on: the view holds the flag while something is
    // actually playing and drops it the moment playback stops or this screen
    // leaves composition. No timers, nothing to leak.
    val view = LocalView.current
    DisposableEffect(state.playing, state.player) {
        val awake = state.playing || state.player == MediaTypes.Player.WEB
        view.keepScreenOn = awake
        onDispose { view.keepScreenOn = false }
    }

    // The view model's functions handed down, the same ones for as long as
    // the view model is (see ChannelActions).
    val actions = remember(vm) { ChannelActions(vm) }
    val onSendChat = actions.sendChat
    val onJumpTo = actions.jumpTo
    val onDeleteItem = actions.deleteItem
    val onAttachPlayer = actions.attachPlayer
    val onPlanStart = actions.planStart
    val onPlaybackFailed = actions.playbackFailed
    val onPersonalPick = actions.personalPick
    val onSyncChange = actions.syncChange
    val onPlaybackEnded = actions.playbackEnded
    val onPlaybackStall = actions.playbackStall
    val onQueueLink = actions.queueLink
    val onStartPm = actions.startPm
    val onToggleIgnore = actions.toggleIgnore
    val onCancelPm = actions.cancelPm

    // The single player surface, hoisted so it survives moving between the
    // compact layout and the fullscreen layout (which PiP also uses). Before
    // this, each of those was a structurally different composable subtree, so
    // toggling fullscreen made Compose tear down and rebuild the whole
    // ExoPlayer from scratch (see ExoSurface's remember { ExoPlayer... }) —
    // that rebuild-and-reconnect was the actual cause of the lag on
    // entering/exiting fullscreen. movableContentOf instead moves the same
    // already-playing instance to wherever it's called from.
    val pipModeState = rememberUpdatedState(isInPictureInPicture)

    val playerContent = remember {
        movableContentOf {
            PlayerSurface(
                media = state.media,
                player = state.player,
                // TV never shows Media3's own touch scrubber/controller —
                // there's no touchscreen to drive it with, and it would
                // otherwise sit on screen fighting the D-pad Down/Up view
                // transition (video <-> chat) added for TV below.
                showControls = !fullscreen && !pipModeState.value && !isTv,
                onHandle = onAttachPlayer,
                onFailed = onPlaybackFailed,
                qualityIndex = state.nativeQualityIndex,
                planStart = onPlanStart,
                modifier = Modifier.fillMaxSize(),
                onEnded = onPlaybackEnded,
                onStall = onPlaybackStall
            )
        }
    }

    // Reported on every recomposition so the Activity's PiP button/state
    // (play vs. pause, whether PiP is even applicable right now) stays
    // current, and cleared when this screen goes away.
    val onTogglePlayPause = actions.togglePlayPause
    // Set when the PiP window is closed (not expanded); see justExitedPip.
    // A plain holder, not state: MainActivity reports this in the same
    // callback that ends PiP, before the recomposition that reads it.
    val pipWindowClosed = remember { booleanArrayOf(false) }
    val onPipLeft: (Boolean) -> Unit = remember(vm) {
        { closed: Boolean ->
            if (closed) pipWindowClosed[0] = true
            vm.onPipLeft(closed)
        }
    }
    SideEffect {
        onPlaybackHostChange(
            PlaybackHost(
                pipEnabled = state.pipEnabled,
                // Only Media3-played items: EMBED and WEB are web pages,
                // whose players and controls aren't set up for a PiP window.
                canPip = state.player != MediaTypes.Player.WEB &&
                    state.player != MediaTypes.Player.EMBED &&
                    state.media != null,
                isPlaying = state.playing,
                onTogglePlayPause = onTogglePlayPause,
                onPipLeft = onPipLeft
            )
        )
    }
    DisposableEffect(Unit) { onDispose { onPlaybackHostChange(null) } }

    // Detected once per composition, not inside an effect, so there is no
    // ordering dependency between the two effects below that both care
    // about "did we just exit PiP" — isInPictureInPicture alone only
    // exposes the current value, never the transition. Written and read
    // synchronously in the same pass (not via a LaunchedEffect) so
    // `fullscreen` is already true by the time this same composition
    // decides, further down, which branch to render.
    var wasInPip by remember { mutableStateOf(isInPictureInPicture) }
    val justExitedPip = wasInPip && !isInPictureInPicture
    if (wasInPip != isInPictureInPicture) wasInPip = isInPictureInPicture

    // Expanding a PiP window reads to the user exactly like tapping the
    // in-app fullscreen button from the channel page: they want the big
    // immersive video back, not the compact chat-and-playlist layout
    // buried underneath it. Force it here rather than leaving the result
    // to whatever `fullscreen` happened to be before backgrounding, or to
    // the physical orientation at the moment (see the guard on
    // lastOrientation below for why that alone isn't reliable either).
    // Only when it was expanded, though. Closed with its X, the Activity is
    // stopped and doesn't recompose until the app is opened again, which
    // also lands here — and must not force landscape fullscreen on someone
    // holding the phone upright.
    if (justExitedPip) {
        if (!pipWindowClosed[0]) fullscreen = true
        pipWindowClosed[0] = false
    }

    // Fullscreen: prefer landscape, hide chrome, restore cleanly on exit.
    // "Chrome" here includes Android's own system bars — without hiding
    // those too, the nav/status bars stayed visible over a fullscreen video,
    // which is a real problem on a TV where they're never supposed to
    // appear at all.
    LaunchedEffect(fullscreen, isInPictureInPicture) {
        // TV has its own dedicated immersive handling below (it never sets
        // `fullscreen` at all, since it skips the phone layout entirely) —
        // without this bail-out, this effect would see `fullscreen == false`
        // on TV and actively show the system bars back over top of the
        // video the TV branch just hid them for.
        if (isTv) return@LaunchedEffect

        // Exiting PiP and forcing fullscreen back on (the effect above) can
        // land in the very same recomposition: the window is still
        // mid-resize from the system's own PiP-exit animation right as this
        // effect also wants to lock the orientation and hide the system
        // bars. Giving that resize a moment to settle before stacking a
        // second layout change on top of it is cheap insurance against
        // whatever exact race was turning "expand from PiP" into "crash or
        // close the app".
        if (justExitedPip) delay(150.milliseconds)

        val immersive = fullscreen
        // Android throws IllegalStateException("Only fullscreen activities
        // can request orientation") if setRequestedOrientation is called
        // while the activity is in — or still transitioning out of —
        // Picture-in-Picture. That's exactly what could happen here: exiting
        // PiP changes `isInPictureInPicture`, which recomposes this screen,
        // which without this guard would immediately try to force an
        // orientation lock while the system was still mid-transition. The
        // whole block is wrapped in runCatching, not just this call — never
        // let any OEM-specific quirk in here take the app down; worst case
        // the orientation lock or system-bar state is briefly stale until
        // the next recomposition fixes it.
        runCatching {
            if (!isInPictureInPicture) {
                activity?.requestedOrientation =
                    if (immersive) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            controlsVisible = true

            // Not while in PiP: the floating window has no system bars to
            // hide or show, and a request made then can leave a bar
            // animation started but never finished (see
            // rememberSystemBarInsets). Expanding it runs this again.
            if (!isInPictureInPicture) activity?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                if (immersive) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }
    // Belt-and-braces: restore the system bars if this screen is left
    // (back navigation) while still fullscreen, so the bars can't get stuck
    // hidden on whatever screen comes next.
    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // The channel left: its emotes' shared copies go now, not after their
    // wait (see SharedEmotes).
    DisposableEffect(Unit) { onDispose { SharedEmotes.trimIdleSoon() } }

    // Physical rotation drives fullscreen directly, the way a typical video
    // app behaves: turn the phone sideways and the video takes over; turn it
    // back and the normal layout returns. Only a genuine orientation change
    // triggers this (not the initial value) so it never fires on a device
    // that's always one orientation — a tablet held landscape, or a TV —
    // which would otherwise force fullscreen open the moment the channel
    // loads. It also stands down whenever Compatibility View or the
    // provider's own fullscreen already owns the screen — and, critically,
    // while Picture-in-Picture is active: a PiP window is itself a small
    // landscape-shaped rectangle, so Configuration.orientation reports
    // LANDSCAPE for it regardless of how the phone is actually being held.
    // Without this guard, entering PiP looked like "the phone rotated" (sets
    // fullscreen = true) and — worse — exiting PiP back to a portrait phone
    // looked like "the phone rotated back" and reset fullscreen = false
    // right as PiP closed, which is what fed the crash above: it forced an
    // orientation-lock call at exactly the moment the activity was mid-way
    // out of PiP, and it silently threw away whatever fullscreen/compact
    // state the channel was actually in before PiP started.
    //
    // The `return@LaunchedEffect` below comes BEFORE `lastOrientation` is
    // updated, so it stays frozen at the real pre-PiP value for the whole
    // time PiP is up. Updated to PiP's fake LANDSCAPE value, exiting PiP
    // onto a physically portrait phone would read as a genuine rotation and
    // reset fullscreen = false right as the effect above forces it true.
    val configuration = LocalConfiguration.current
    var lastOrientation by remember { mutableIntStateOf(configuration.orientation) }

    LaunchedEffect(configuration.orientation, isInPictureInPicture) {
        if (isTv) return@LaunchedEffect
        if (isInPictureInPicture) return@LaunchedEffect
        val previous = lastOrientation
        lastOrientation = configuration.orientation
        if (previous == configuration.orientation) return@LaunchedEffect
        if (state.player == MediaTypes.Player.WEB) return@LaunchedEffect
        when (configuration.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> fullscreen = true
            Configuration.ORIENTATION_PORTRAIT -> fullscreen = false
            else -> Unit
        }
    }

    // Whether the navigation bar is dimmed with the lights; see below.
    val navBarDimmedState = remember { mutableStateOf(false) }
    // Android's own navigation bar is drawn by the system, over the app, and
    // by default follows the phone's light/dark setting: on a phone in light
    // mode that meant a light grey three-button bar against this always-dark
    // screen. Here it's see-through, so the screen's own background shows
    // behind its buttons, which are light to match; back to the app's usual
    // styling when this screen goes (MainActivity). The status bar at the top
    // has a dark clock and icons whatever the phone's setting: they sit
    // quietly on the dark screen, which is less distracting. The sheets that
    // open over this screen match (ChannelSheetProperties).
    //
    // While the lights are fully down the buttons turn dark, so they're
    // dimmed along with the screen behind them (the dark layer reaches under
    // the bar, but not the buttons, which the system draws). Back still
    // works the same; only how they look changes (set by the windowed layout
    // below; fullscreen hides the bars). Re-applied after every
    // configuration change, a rotation included: androidx's enableEdgeToEdge
    // puts the app's default styling back on each one (MainActivity's first
    // call leaves a listener for that), so going fullscreen and back brought
    // the light bar back.
    val componentActivity = activity as? ComponentActivity
    LaunchedEffect(componentActivity, configuration) {
        snapshotFlow { navBarDimmedState.value }.collect { navBarDimmed ->
            componentActivity?.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT
                ),
                navigationBarStyle = if (navBarDimmed) {
                    SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                }
            )
        }
    }
    // Auto-hide overlay controls while fullscreen.
    LaunchedEffect(controlsVisible, fullscreen, hybridChatOn) {
        if (fullscreen && controlsVisible) {
            // With hybrid chat on, its message box comes up with them (see
            // HybridChatLayer): they stay long enough to reach it.
            delay((if (hybridChatOn) HYBRID_CONTROLS_MS else CONTROLS_AUTO_HIDE_MS).milliseconds)
            controlsVisible = false
        }
    }

    // Fullscreen (and any open panel) intercepts back first, closing itself
    // instead of leaving the channel.
    BackHandler(enabled = fullscreen || openPanel != null) {
        when {
            fullscreen -> fullscreen = false
            openPanel != null -> openPanel = null
        }
    }

    // Fire TV / Android TV: no title bar, no bottom playlist/users/poll bar —
    // straight to full-bleed video the moment the channel opens, immersive
    // (system bars hidden) the same way the phone's own fullscreen is.
    // Down/Up move between fullscreen video and chat as a real view
    // transition (chat becomes the visible screen, not just focus while
    // video stays on top) — see tvShowingChat below. Back backs out of chat
    // first if it's open, then leaves the channel, same as the phone's
    // fullscreen Back handling backs out of fullscreen first.
    if (isTv) {
        // Whether chat is the visible view right now. playerContent() below
        // is still called unconditionally either way — see the
        // movableContentOf note on its declaration above for why it can
        // only ever be called from exactly one place in the composition —
        // so this can only ever be "draw chat as a sibling on top of the
        // always-mounted video Box", never a branch that swaps the video
        // composable out entirely. That's also exactly what keeps playback
        // (position, sync, connection, rate) completely undisturbed by
        // moving between the two: the video is never torn down or rebuilt,
        // only what's drawn over it changes.
        var tvShowingChat by remember { mutableStateOf(false) }
        // Personal/unsynced browsing (see ChannelViewModel.pickPersonal) has
        // no chat access on TV at all — Down goes straight to the playlist
        // instead, below, so this and tvShowingChat are mutually exclusive
        // by construction (only one Down handler ever sets either one).
        var tvShowingPlaylist by remember { mutableStateOf(false) }
        val videoFocusRequester = remember { FocusRequester() }
        // Hybrid chat (Settings, on TV): the channel's chat down one side of
        // the video, as the phone's is in fullscreen, with nothing in it to
        // stop on while watching. ↓ brings its message box up with the remote
        // on it (OK to type; sent, or left alone, and it's gone again), ← goes
        // to the box's CC button when the video has subtitles, and on to the
        // vote to skip when the channel takes one, and ↑ or Back
        // go back to the video; it's the chat, so ↓ goes nowhere else (not to
        // the chat screen, nor the playlist). Back on the video puts
        // it away for this visit, leaving a quiet "↓ Show chat" in its corner
        // with what's come in since, and ↓ brings it back. Never with the
        // Nico comments, should they be on. Nor with sync off, when TV has no
        // chat at all, and ↓ is the playlist's (see tvShowingPlaylist): back
        // in sync, it's back.
        val tvHybridOn = state.hybridChatTv && !chatOverlayOn && state.syncEnabled
        var tvHybridHidden by remember { mutableStateOf(false) }
        var tvHybridHiddenAfterSeq by remember { mutableLongStateOf(Long.MIN_VALUE) }
        // The remote's in its message box (or the box's send button, or its
        // CC or vote button, or the CC button's menu: the box's row).
        var tvHybridInBox by remember { mutableStateOf(false) }
        val tvHybridBox = remember { FocusRequester() }
        // The box's CC button, at its start (← from the box), when the video
        // has subtitles, as on the full chat screen, and left of that the vote
        // to skip, when there's one to cast: the box stays up while the
        // remote's on either or in CC's menu.
        val voteskip = state.voteskip
        val tvHybridVote = remember { FocusRequester() }
        var tvHybridVoteFocused by remember { mutableStateOf(false) }
        val tvHybridCc = remember { FocusRequester() }
        val tvHybridCcAvailable = state.subtitles.available && state.player != MediaTypes.Player.WEB
        var tvHybridCcFocused by remember { mutableStateOf(false) }
        var tvHybridCcMenu by remember { mutableStateOf(false) }
        // Gone with the next video having none: nothing left to hold the box up.
        LaunchedEffect(tvHybridCcAvailable) {
            if (!tvHybridCcAvailable) {
                tvHybridCcFocused = false
                tvHybridCcMenu = false
            }
        }
        LaunchedEffect(voteskip == null) { if (voteskip == null) tvHybridVoteFocused = false }
        // Left alone on CC or the vote, back to the video, as the box itself
        // goes when it's left alone: it would stay over the subtitles CC just
        // turned on. Not from CC's menu, nor with something typed and not
        // sent; each use starts the wait again.
        LaunchedEffect(tvHybridCcFocused, tvHybridVoteFocused, tvHybridCcMenu, state.subtitles, state.votedSkip) {
            if (!tvHybridCcFocused && !tvHybridVoteFocused || tvHybridCcMenu) return@LaunchedEffect
            delay(HYBRID_BOX_IDLE_MS.milliseconds)
            if (chatBox.draft.text.isEmpty()) runCatching { videoFocusRequester.requestFocus() }
        }
        val tvHybridInRow = tvHybridInBox || tvHybridCcMenu
        // What's playing, up for a few seconds since ↑ was last pressed (each
        // press counted, so that one more starts the wait again); 0, it isn't
        // (see TvNowPlaying, and tvPlayingFits, below).
        var tvPlayingUp by remember { mutableIntStateOf(0) }

        BackHandler {
            when (
                tvBack(
                    tvShowingChat, tvShowingPlaylist, inBox = tvHybridOn && tvHybridInRow,
                    hybridShowing = tvHybridOn && !tvHybridHidden, playingUp = tvPlayingUp > 0
                )
            ) {
                TvBack.CLOSE_FULL_CHAT -> tvShowingChat = false
                TvBack.CLOSE_PLAYLIST -> tvShowingPlaylist = false
                TvBack.LEAVE_BOX -> runCatching { videoFocusRequester.requestFocus() }
                TvBack.CLOSE_PLAYING -> tvPlayingUp = 0
                TvBack.HIDE_CHAT -> {
                    tvHybridHiddenAfterSeq = messages.value.lastOrNull()?.seq ?: Long.MIN_VALUE
                    tvHybridHidden = true
                }
                TvBack.LEAVE_CHANNEL -> onBack()
            }
        }
        LaunchedEffect(Unit) {
            runCatching { videoFocusRequester.requestFocus() }
            runCatching {
                activity?.window?.let { window ->
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
        // Re-focus the video surface every time chat OR the playlist closes,
        // so a plain Down press works again immediately without first
        // navigating back to it — there's nothing else on the video screen
        // to focus instead.
        LaunchedEffect(tvShowingChat, tvShowingPlaylist) {
            if (!tvShowingChat && !tvShowingPlaylist) runCatching { videoFocusRequester.requestFocus() }
        }
        // And out of hybrid chat's message box (sent, left alone a while, ↑,
        // or hybrid chat itself gone, with sync turned off): back on the
        // video, not on nothing, which would leave the remote's next press
        // dead. A frame first: focus on its way back into the row (CC's menu
        // closing puts it back on CC) gets there before this looks.
        LaunchedEffect(tvHybridInRow, tvHybridOn) {
            if (tvHybridInRow && tvHybridOn) return@LaunchedEffect
            withFrameNanos { }
            val inRow = tvHybridInBox || tvHybridCcMenu
            if ((!inRow || !tvHybridOn) && !tvShowingChat && !tvShowingPlaylist) {
                runCatching { videoFocusRequester.requestFocus() }
            }
        }
        val overlayOpen = tvShowingChat || tvShowingPlaylist

        // What the notice along the bottom says (see DisconnectedNotice,
        // below), or null for none: kicked, or the channel can't be reached
        // and nothing's trying any more, which used to be a black screen
        // with no word of it. That one not over a video of the user's own
        // (sync off), which plays on without the channel.
        val notice = state.kicked ?: if (
            state.connection == ConnectionState.FAILED && (state.syncEnabled || state.media == null)
        ) state.statusMessage ?: "Could not connect" else null
        // Its buttons go with it, and the remote's focus with them: back on
        // the video, as above.
        LaunchedEffect(notice == null) {
            if (notice == null && !overlayOpen && !tvHybridInRow) runCatching { videoFocusRequester.requestFocus() }
        }

        // In sync, ↑ shows what's playing: with something playing, and nothing
        // over the video (put away, should something come). Not on the CyTube
        // page, which says it itself.
        val tvPlayingFits = state.syncEnabled && state.media != null && state.player != MediaTypes.Player.WEB &&
            notice == null && !overlayOpen
        LaunchedEffect(tvPlayingUp, tvPlayingFits) {
            if (tvPlayingUp == 0) return@LaunchedEffect
            if (tvPlayingFits) delay(TvNowPlaying.SHOW_MS.milliseconds)
            tvPlayingUp = 0
        }

        // With sync off the video is the user's own to play, pause and seek
        // (TvTransport): OK, Left and Right, and a remote's media keys, with
        // a bar along the bottom showing where it is. Synced, the channel
        // decides, as before.
        val ownControls = !state.syncEnabled && state.player != MediaTypes.Player.WEB
        val transport = remember { TvTransport() }
        // Bumped as the player is asked where it is, and as a control is
        // used: what the bar redraws on.
        var transportTick by remember { mutableLongStateOf(0L) }
        LaunchedEffect(ownControls) {
            if (!ownControls) {
                transport.reset()
                transportTick = SystemClock.uptimeMillis()
                return@LaunchedEffect
            }
            while (true) {
                vm.ownPlaybackStatus()?.let { transport.onStatus(it, SystemClock.uptimeMillis()) }
                val now = SystemClock.uptimeMillis()
                transportTick = now
                // Often while the bar is up, so its time moves smoothly;
                // now and then otherwise, to notice a pause made some other
                // way (a remote's own play/pause button).
                delay((if (transport.visibleAt(now)) TV_TRANSPORT_REFRESH_MS else TV_TRANSPORT_IDLE_REFRESH_MS).milliseconds)
            }
        }
        // OK (or a remote's play/pause) plays or pauses; Left and Right (or
        // rewind and fast-forward) seek, and keep seeking while held; Up
        // just shows the bar. True when it was one of those.
        fun onTransportKey(event: KeyEvent): Boolean {
            val action = TvKeys.actionFor(
                event.key, pressed = event.type == KeyEventType.KeyDown, repeatCount = event.nativeKeyEvent.repeatCount
            ) ?: return false
            val now = SystemClock.uptimeMillis()
            when (action) {
                TvKeyAction.TOGGLE -> vm.togglePlayPauseOwn()?.let { transport.onToggled(it, now) }
                TvKeyAction.PLAY -> vm.setPlayingOwn(true)?.let { transport.onToggled(it, now) }
                TvKeyAction.PAUSE -> vm.setPlayingOwn(false)?.let { transport.onToggled(it, now) }
                TvKeyAction.BACK ->
                    transport.seekBy(-TvTransport.SEEK_STEP_SECONDS, now)?.let(vm::seekOwn) ?: transport.touch(now)
                TvKeyAction.FORWARD ->
                    transport.seekBy(TvTransport.SEEK_STEP_SECONDS, now)?.let(vm::seekOwn) ?: transport.touch(now)
                TvKeyAction.SHOW -> transport.touch(now)
                TvKeyAction.NONE -> return true
            }
            transportTick = now
            return true
        }

        // CyTubeChannelTheme wraps this the same way it wraps the windowed
        // Scaffold below — without it, TvChatView's ChatPanel and its Nico
        // toggle square inherit whatever the ambient app theme happens to be
        // instead of the channel's own always-readable-on-dark palette, and
        // (worse) nothing here uses a Surface the way Scaffold does for the
        // windowed layout, so LocalContentColor never gets set at all and
        // falls back to its plain Compose default of black — black chat text
        // and a black on/off square on a near-black screen. TvChatView's own
        // Surface (below) is what actually fixes the content color; this is
        // what makes MaterialTheme.colorScheme resolve to the right palette
        // for it to use.
        CyTubeChannelTheme {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .focusGroup()
                    .focusRequester(videoFocusRequester)
                    // Not while chat or the playlist is up: left focused
                    // under one, the video kept the remote, and its next
                    // press landed on whatever was nearest in the view on
                    // top (the playlist's search box, keyboard and all).
                    .focusProperties { canFocus = !overlayOpen }
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        when {
                            overlayOpen -> false
                            event.key == Key.DirectionDown -> {
                                // Personally browsing (sync off): straight to the
                                // playlist, never chat — see tvShowingPlaylist's
                                // own comment above for why the two never both
                                // apply. Synced (the ordinary case): the chat
                                // view; or, with hybrid chat, only its message
                                // box (and put away, it comes back first: see
                                // tvDown). On release; the press itself is kept
                                // from an embedded page underneath too.
                                if (event.type == KeyEventType.KeyUp) {
                                    when (tvDown(state.syncEnabled, hybridOn = tvHybridOn, hybridHidden = tvHybridHidden)) {
                                        TvDown.SHOW_CHAT -> tvHybridHidden = false
                                        TvDown.MESSAGE_BOX -> runCatching { tvHybridBox.requestFocus() }
                                        TvDown.FULL_CHAT -> tvShowingChat = true
                                        TvDown.PLAYLIST -> tvShowingPlaylist = true
                                    }
                                }
                                true
                            }
                            // Not under the notice: OK goes to its buttons.
                            ownControls && notice == null -> onTransportKey(event)
                            // An embedded page gets the press as well, as it
                            // always has.
                            tvPlayingFits && event.key == Key.DirectionUp -> {
                                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) tvPlayingUp++
                                state.player != MediaTypes.Player.EMBED
                            }
                            else -> false
                        }
                    }
            ) {
                if (state.player == MediaTypes.Player.WEB) {
                    // Left running when the app goes to the background,
                    // like the other players. Once the saved login has been
                    // looked up (see rememberSavedLogin).
                    val login = rememberSavedLogin()
                    if (login != null) {
                        WebCompatView(
                            baseUrl = Graph.BASE_URL,
                            channel = channel,
                            authCookie = login.cookie,
                            loginRemembered = login.remembered,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    // An embedded page keeps off the remote's focus while
                    // chat or the playlist covers it (see LocalPlayerCovered).
                    CompositionLocalProvider(LocalPlayerCovered provides overlayOpen) { playerContent() }
                }

                // Exactly the same overlay the phone's fullscreen player
                // uses — reused as-is, not a separate TV implementation.
                // Independent of tvShowingChat on purpose: turning this on
                // from the TV chat view below and then pressing Up must
                // show it still active over the video, and moving back and
                // forth between video and chat must never turn it off by
                // itself — only the explicit toggle in TvChatView does.
                if (chatOverlayOn) {
                    WithMessages(messages) { msgs ->
                        NekoChatOverlay(
                            messages = msgs,
                            showEmotes = state.showEmotes,
                            emotes = state.emotes,
                            state = nekoState,
                            emotesOnly = state.nicoEmotesOnly,
                            textOnly = state.nicoTextOnly,
                            emoteOpacity = state.nicoEmoteOpacity,
                            speed = state.nicoSpeed,
                            // Spoilers shown, as TV chat shows them (there's
                            // no tap to reveal one with) — which is also how
                            // each message was drawn ahead as it arrived.
                            revealSpoilers = true
                        )
                    }
                }

                // No Column to slot this into on TV like the phone layout has —
                // an overlay is the only way a disconnect ever becomes visible
                // here at all. Without it a dropped connection on TV was just a
                // frozen black screen with no explanation and no way to retry.
                if (notice != null) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(32.dp)) {
                        DisconnectedNotice(reason = notice, onRetry = vm::retry, onBack = onBack)
                    }
                }
            }

            val chatAtStart = state.hybridChatRight != (LocalLayoutDirection.current == LayoutDirection.Ltr)
            // ↑ in sync: what's playing, along the top, where neither the
            // subtitles nor the newest messages are. Under hybrid chat, its
            // words beside the messages (or its Show chat), not beneath them.
            AnimatedVisibility(
                visible = tvPlayingUp > 0 && tvPlayingFits,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(400)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                        .padding(top = 28.dp, bottom = 48.dp)
                ) {
                    state.media?.let { media ->
                        TvNowPlayingText(
                            title = media.title,
                            length = media.seconds,
                            time = vm::roomTime,
                            next = remember(state.playlist, state.currentUid) { TvNowPlaying.next(state.playlist, state.currentUid) },
                            modifier = if (tvHybridOn) {
                                Modifier.padding(horizontal = TV_HYBRID_EDGE_H).clearOfHybridChat(atEnd = !chatAtStart)
                                    .padding(horizontal = 16.dp)
                            } else {
                                Modifier.padding(horizontal = 48.dp)
                            }
                        )
                    }
                }
            }

            if (state.hybridChatTv) {
                HybridChatLayer(
                    // Not under the chat screen or the playlist (it slides
                    // back in as they close), nor with Nico on or sync off.
                    visible = tvHybridOn && !tvHybridHidden && !overlayOpen,
                    instant = false,
                    onRight = state.hybridChatRight,
                    onTapVideo = {}
                ) { chatModifier ->
                    HybridChatTheme {
                        ChatPanel(
                            // Read here, so new chat recomposes the chat alone.
                            messages = messages.value,
                            canSend = state.connection == ConnectionState.CONNECTED,
                            disabledHint = chatUnavailableHint(state.connection),
                            showEmotes = state.showEmotes,
                            emotes = state.emotes,
                            onSend = onSendChat,
                            highlightName = state.localUser,
                            chatFilter = state.chatFilters.messages,
                            nameFlairs = state.nameFlairs,
                            // Snow, with channel backgrounds on in Settings.
                            snowfall = state.snowfall.takeIf { state.fallingEffects },
                            drinkCount = state.drinkCount,
                            nameColors = state.nameColors,
                            coolingDown = state.chatCoolingDown,
                            // As TV's chat view: nothing in the list to stop on,
                            // and no emote sheet to pick from with a remote.
                            messagesFocusable = false,
                            showEmotePickerButton = false,
                            inputFieldModifier = Modifier.focusRequester(tvHybridBox),
                            // Up while the remote's on CC (or in its menu) or
                            // on the vote.
                            showBox = tvHybridCcAvailable && (tvHybridCcFocused || tvHybridCcMenu) ||
                                voteskip != null && tvHybridVoteFocused,
                            boxLeading = if (!tvHybridCcAvailable && voteskip == null) null else {
                                {
                                    Row(
                                        Modifier.padding(start = 6.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // → on to CC, or the box; ↓, like ↑, is
                                        // the box's own (see below).
                                        if (voteskip != null) {
                                            TvVoteskipButton(
                                                vote = voteskip,
                                                onVote = vm::voteSkip,
                                                focusRequester = tvHybridVote,
                                                onFocus = { tvHybridVoteFocused = it },
                                                onRight = {
                                                    runCatching { (if (tvHybridCcAvailable) tvHybridCc else tvHybridBox).requestFocus() }
                                                },
                                                onDown = {}
                                            )
                                        }
                                        if (tvHybridCcAvailable) {
                                            Box(Modifier.onFocusChanged { tvHybridCcFocused = it.hasFocus }) {
                                                TvSubtitleButton(
                                                    options = state.subtitles,
                                                    onSelect = vm::selectSubtitle,
                                                    focusRequester = tvHybridCc,
                                                    onFocused = {},
                                                    onLeft = { if (voteskip != null) runCatching { tvHybridVote.requestFocus() } },
                                                    onRight = { runCatching { tvHybridBox.requestFocus() } },
                                                    onDown = {},
                                                    onMenuOpen = { tvHybridCcMenu = it }
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            overVideo = true,
                            groupMessages = true,
                            overVideoOpacity = state.hybridChatOpacity,
                            overVideoOnRight = state.hybridChatRight,
                            fadeOldMessages = state.hybridChatDims,
                            overVideoTextScale = state.hybridChatTextSize,
                            focusPmOnOpen = false,
                            box = chatBox,
                            // Clear of a TV's edges, which some sets crop. From
                            // the box (or its send button), ↑ goes back to the
                            // video, and ↓ nowhere: both presses taken whole,
                            // so the default focus search never goes anywhere
                            // else.
                            modifier = chatModifier
                                .padding(horizontal = TV_HYBRID_EDGE_H, vertical = TV_HYBRID_EDGE_V)
                                .onFocusChanged { tvHybridInBox = it.hasFocus }
                                .onPreviewKeyEvent { event ->
                                    when (event.key) {
                                        Key.DirectionUp -> {
                                            if (event.type == KeyEventType.KeyUp) runCatching { videoFocusRequester.requestFocus() }
                                            true
                                        }
                                        Key.DirectionDown -> true
                                        else -> false
                                    }
                                }
                        )
                    }
                }
                // Put away: what's come in since, and that ↓ brings it back.
                if (tvHybridOn && tvHybridHidden && !overlayOpen) {
                    HybridChatToggle(
                        showing = false,
                        messages = messages,
                        since = tvHybridHiddenAfterSeq,
                        localName = state.localUser,
                        onClick = null,
                        modifier = Modifier.align(if (chatAtStart) Alignment.TopStart else Alignment.TopEnd)
                            .padding(horizontal = TV_HYBRID_EDGE_H, vertical = TV_HYBRID_EDGE_V)
                    )
                }
            }

            // Over hybrid chat, so its time and progress are never under the
            // messages. Never focused: the keys are the video's.
            if (ownControls && !overlayOpen && notice == null) {
                val now = transportTick
                val status = transport.status
                if (status != null && transport.visibleAt(now)) {
                    TvTransportBar(
                        positionSeconds = transport.positionAt(now) ?: status.positionSeconds,
                        lengthSeconds = status.lengthSeconds,
                        paused = status.paused,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            // Drawn as a sibling ON TOP of the video Box, filling the whole
            // screen — chat genuinely becomes the visible view, not a panel
            // squeezed in alongside a still-showing video.
            if (tvShowingChat) {
                WithMessages(messages) { msgs ->
                    TvChatView(
                        channel = state.channel,
                        connection = state.connection,
                        emotes = state.emotes,
                        localUser = state.localUser,
                        messages = msgs,
                        nameColors = state.nameColors,
                        player = state.player,
                        showEmotes = state.showEmotes,
                        subtitles = state.subtitles,
                        voteskip = voteskip,
                        chatFilter = state.chatFilters.messages,
                        nameFlairs = state.nameFlairs,
                        onSendChat = onSendChat,
                        chatOverlayOn = chatOverlayOn,
                        onToggleChatOverlay = { chatOverlayOn = !chatOverlayOn },
                        onSelectSubtitle = vm::selectSubtitle,
                        onVoteSkip = vm::voteSkip,
                        chatBox = chatBox,
                        onExit = { tvShowingChat = false },
                        modifier = Modifier.fillMaxSize(),
                        chatCoolingDown = state.chatCoolingDown
                    )
                }
            }
            if (tvShowingPlaylist) {
                TvPlaylistView(
                    personalPickUid = state.personalPickUid,
                    playlist = state.playlist,
                    onPersonalPick = onPersonalPick,
                    onExit = { tvShowingPlaylist = false },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        }

        // See PlaybackDialogs' own doc comment: without this, a
        // password-protected channel was simply unjoinable on TV, and a
        // native playback failure was a silent black screen with no offer
        // to fall back to WebView.
        PlaybackDialogs(
            compatOffer = state.compatOffer,
            needsPassword = state.needsPassword,
            passwordWasWrong = state.passwordWasWrong,
            playbackOffer = state.playbackOffer,
            vm = vm,
            passwordDraft = passwordDraft,
            onPasswordDraftChange = { passwordDraft = it },
            onBack = onBack
        )
        return
    }

    // Fullscreen, and picture-in-picture too: one layout for both, so going
    // into PiP from fullscreen, or expanding PiP (which lands in fullscreen,
    // see justExitedPip above), never moves the player between layouts.
    // Moving it between layouts while the PiP window is still resizing
    // crashes Compose ("Cannot insert LayoutNode ... because it already has
    // a parent"). In PiP the
    // controls, chat overlay and PM notice are hidden — the system draws its
    // own play/pause (wired up in MainActivity).
    if (fullscreen || isInPictureInPicture) {
        FullscreenPlayer(
            inPip = isInPictureInPicture,
            emotes = state.emotes,
            media = state.media,
            messages = messages,
            nicoEmotesOnly = state.nicoEmotesOnly,
            nicoTextOnly = state.nicoTextOnly,
            nicoEmoteOpacity = state.nicoEmoteOpacity,
            nicoSpeed = state.nicoSpeed,
            player = state.player,
            showEmotes = state.showEmotes,
            unreadPm = unreadPm,
            controlsVisible = controlsVisible,
            onToggleControls = { controlsVisible = !controlsVisible },
            onExit = { fullscreen = false },
            chatOverlayOn = chatOverlayOn,
            nekoState = nekoState,
            playerContent = playerContent,
            // Chat isn't on screen in fullscreen, so a new PM gets a pill;
            // tapping it drops back to the windowed layout ready to reply.
            onOpenPm = {
                unreadPm?.from?.let(onStartPm)
                vm.markPmsRead()
                fullscreen = false
            },
            // Hybrid chat (Hybrid, on the top bar's chat button): the
            // channel's chat over the video, right here in fullscreen. Phone
            // only, as this whole layout is (TV returned above). See
            // HybridChatLayer.
            hybridChat = if (!hybridChatOn) null else { chatModifier, focusPm ->
                CyTubeChannelTheme {
                    HybridChatTheme {
                        ChatPanel(
                            // Read here, so new chat recomposes the chat alone.
                            messages = messages.value,
                            canSend = state.connection == ConnectionState.CONNECTED,
                            disabledHint = chatUnavailableHint(state.connection),
                            showEmotes = state.showEmotes,
                            emotes = state.emotes,
                            onSend = onSendChat,
                            highlightName = state.localUser,
                            onStartPm = if (state.localUser != null) onStartPm else null,
                            pmTarget = state.pmTarget,
                            onCancelPm = onCancelPm,
                            chatFilter = state.chatFilters.messages,
                            nameFlairs = state.nameFlairs,
                            // Snow, with channel backgrounds on in Settings.
                            snowfall = state.snowfall.takeIf { state.fallingEffects },
                            drinkCount = state.drinkCount,
                            nameColors = state.nameColors,
                            groupMessages = state.groupChat,
                            sentChat = if (state.messageRecall) state.sentChat else SentChat.EMPTY,
                            recentEmotes = state.recentEmotes,
                            coolingDown = state.chatCoolingDown,
                            overVideo = true,
                            overVideoOpacity = state.hybridChatOpacity,
                            overVideoOnRight = state.hybridChatRight,
                            fadeOldMessages = state.hybridChatDims,
                            overVideoTextScale = state.hybridChatTextSize,
                            // Beside the messages is the video: a tap there
                            // brings its controls up or down, and the message
                            // box comes and goes with them.
                            onTapOutside = { controlsVisible = !controlsVisible },
                            showBox = controlsVisible,
                            focusPmOnOpen = focusPm,
                            box = chatBox,
                            modifier = chatModifier
                        )
                    }
                }
            },
            // With hybrid chat, a PM is answered right there in fullscreen.
            onReplyPmHere = {
                unreadPm?.from?.let(onStartPm)
                vm.markPmsRead()
            },
            onPmsSeen = { vm.markPmsRead() },
            hybridChatOnRight = state.hybridChatRight,
            localName = state.localUser
        )
        // What needs an answer comes up over fullscreen too, as it does on
        // the page underneath (and on TV): it was only seen on leaving
        // fullscreen, with nothing to say why the video had stopped. Not in
        // PiP, which has no room for it, and lands here when it's expanded.
        if (!isInPictureInPicture) {
            // Out of fullscreen first, or home stays locked sideways.
            val leave = { fullscreen = false; onBack() }
            CyTubeChannelTheme {
                state.kicked?.let { reason ->
                    Box(
                        Modifier.fillMaxSize()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        DisconnectedNotice(reason = reason, onRetry = vm::retry, onBack = leave)
                    }
                }
                PlaybackDialogs(
                    compatOffer = state.compatOffer,
                    needsPassword = state.needsPassword,
                    passwordWasWrong = state.passwordWasWrong,
                    playbackOffer = state.playbackOffer,
                    vm = vm,
                    passwordDraft = passwordDraft,
                    onPasswordDraftChange = { passwordDraft = it },
                    onBack = leave,
                    // The page isn't a fullscreen one.
                    onWebView = { fullscreen = false }
                )
            }
        }
        return
    }

    // Windowed phone layout: chat is right there below the video, so a PM
    // that arrives now is seen as it lands.
    LaunchedEffect(unreadPm) {
        if (unreadPm != null) vm.markPmsRead()
    }

    // The system bars' real size, not Compose's animated copy — see
    // rememberSystemBarInsets.
    val barInsets = rememberSystemBarInsets()

    val webMode = state.player == MediaTypes.Player.WEB
    // Bumped by tapping the channel name in Compatibility View: the page is
    // loaded again (see WebCompatView), where elsewhere that tap rejoins
    // (ChannelViewModel.refresh) — which here would be a second session.
    var webReloads by remember { mutableIntStateOf(0) }
    // Video the windowed layout can dim around: not Compatibility View,
    // which is the whole page rather than a video.
    val canDimAround = !webMode && state.media != null

    // Lights down stays down whatever playback does (pausing, a new video,
    // buffering, a dropped connection): only a touch around the video brings
    // the lights partly up, for a few seconds (peeking), or the Lights down
    // switch (in the ⋮ sheet) turning it off. The one exception is typing, which a touch starts: with the
    // keyboard open, the message box being written in stays lit.
    var peeking by remember { mutableStateOf(false) }
    var peeks by remember { mutableIntStateOf(0) }
    LaunchedEffect(peeks) {
        if (peeks == 0) return@LaunchedEffect
        peeking = true
        delay(LIGHTS_PEEK_MS.milliseconds)
        peeking = false
    }
    val lightsAreDown = lightsDown && canDimAround && !peeking && !WindowInsets.isImeVisible
    val currentLightsAreDown by rememberUpdatedState(lightsAreDown)
    // A touch around the video only lifts the dark part of the way
    // (LIGHTS_PEEK_LIFT), and that fade, and the one back down after it, is
    // a little slower and smoother than the Lights down switch's.
    var fadeFromTouch by remember { mutableStateOf(false) }
    val lightsDim = state.lightsDownDim
    val dimTarget = when {
        !lightsDown || !canDimAround || WindowInsets.isImeVisible -> 0f
        peeking -> lightsDim * (1f - LIGHTS_PEEK_LIFT)
        else -> lightsDim
    }
    val navBarDimmedNow = dimTarget == lightsDim
    SideEffect { navBarDimmedState.value = navBarDimmedNow }
    // One short fade each way, then still: nothing animates while it sits.
    val dimAnimation = animateFloatAsState(
        targetValue = dimTarget,
        animationSpec = when {
            fadeFromTouch -> tween(
                if (peeking) LIGHTS_PEEK_UP_MS else LIGHTS_PEEK_DOWN_MS,
                easing = LIGHTS_PEEK_EASING
            )
            // The Lights down switch: down eases in and out; up starts at
            // full speed, so the tap is answered at once.
            dimTarget == lightsDim -> tween(LIGHTS_DOWN_MS, easing = FastOutSlowInEasing)
            else -> tween(LIGHTS_UP_MS, easing = LinearOutSlowInEasing)
        },
        label = "lightsDown"
    )
    // Where the video is, in the Box around the Scaffold: left undimmed, and
    // taps there go to the player as usual.
    var videoInRoot by remember { mutableStateOf(Rect.Zero) }
    var screenInRoot by remember { mutableStateOf(Offset.Zero) }

    // The channel's picture is up behind the top of the screen (see
    // ChannelBackdrop): the top bar and the Scaffold let it show through.
    // Never with backgrounds off in Settings.
    val showingBackdrop = !webMode && state.channelBackgrounds &&
        backdropShown != null && backdropShown == state.backdrop?.url

    CyTubeChannelTheme {
    Box(
        Modifier
            .fillMaxSize()
            // The page colour here rather than only on the Scaffold, which
            // goes see-through over the channel's picture.
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { screenInRoot = it.positionInRoot() }
            // Touching the screen anywhere around the video brings the
            // lights partly up for a few seconds, and does whatever it would anyway
            // (everything stays usable while dimmed). Touching it again while
            // they're up, scrolling chat say, keeps them up a while longer.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!currentLightsAreDown && !peeking) return@awaitEachGesture
                    if (videoInRoot.translate(-screenInRoot).contains(down.position)) return@awaitEachGesture
                    fadeFromTouch = true
                    peeks++
                }
            }
    ) {
    if (!webMode && state.channelBackgrounds) {
        ChannelBackdrop(
            backdrop = state.backdrop,
            // The strip above the video, whether or not anything plays;
            // the video, its title, the channel notice and the chat stay as
            // they are.
            heightPx = (videoInRoot.top - screenInRoot.y).roundToInt(),
            onShown = { backdropShown = it },
            onBroken = vm::backdropBroken
        )
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = if (showingBackdrop) Color.Transparent else MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                windowInsets = barInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                // The room's original top-bar grey, over the Slate page. The
                // action icons are grey so the channel name leads; the ones
                // that can be "on" (the favorite star) show it by their shape.
                // See-through over the channel's picture, when it's up.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (showingBackdrop) Color.Transparent else ChannelTopBar,
                    scrolledContainerColor = if (showingBackdrop) Color.Transparent else ChannelTopBar,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                title = {
                    // Tapping the channel name reconciles with the server —
                    // playlist, player and leader/sync state. It's here, not
                    // a pull-to-refresh gesture one swipe away from anyone
                    // scrolling chat, and ChannelViewModel.refresh() has its
                    // own cooldown (see there) so repeated taps can't be
                    // turned into a request flood against the channel server.
                    // In Compatibility View it loads the page again instead.
                    Column(
                        Modifier
                            // The label is what a tap does: a screen reader
                            // still reads the name and the line under it.
                            .clickable(onClickLabel = "Refresh channel") { if (webMode) webReloads++ else vm.refresh() }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(channel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (state.refreshing) {
                                Spacer(Modifier.width(8.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                        ConnectionLine(state)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Compact buttons: 36dp wide instead of the usual 48dp
                    // touch box (TopBarButton), so the icons sit closer
                    // together and leave the channel name more room, while
                    // each is still its own target, side by side with no
                    // overlap.
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides TOP_BAR_BUTTON_SIZE) {
                        // Leftmost, with the CC button: the two that only show
                        // up once the channel or the video says so, so their
                        // arrival moves nothing else along.
                        state.voteskip?.let { VoteskipButton(voted = it.voted, tally = it.tally, onVote = vm::voteSkip) }
                        // Only when the playing item has subtitles: a custom
                        // manifest's textTracks, Google Drive's, YouTube's
                        // captions, or ones inside the stream itself. Left of
                        // the mute toggle.
                        if (state.subtitles.available &&
                            state.player != MediaTypes.Player.WEB
                        ) {
                            SubtitleButton(options = state.subtitles, onSelect = vm::selectSubtitle)
                        }
                        // Dedicated mute toggle, immediately left of the chat
                        // button. Backed by PlayerHandle.setVolume (already
                        // implemented by every native/GDrive handle) via
                        // ChannelViewModel.toggleMute — purely an audio flag, so
                        // toggling it never pauses, seeks, or otherwise disrupts
                        // playback. EMBED/WEB have no PlayerHandle to mute (see
                        // PlayerSurface), so the button is hidden rather than
                        // shown greyed-out doing nothing.
                        if (state.player != MediaTypes.Player.WEB &&
                            state.player != MediaTypes.Player.EMBED
                        ) {
                            IconButton(onClick = vm::toggleMute, modifier = TopBarButton) {
                                Icon(
                                    if (state.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (state.muted) "Unmute" else "Mute"
                                )
                            }
                        }
                        // Chat over the video, one button for its modes, as
                        // they don't work together: Off, Nico or Hybrid, from
                        // a small menu (a popup: a tap outside it only closes
                        // it). Its mark is the mode's, Nico's square or hybrid
                        // chat's triangle, filled while one's on, outlined in
                        // the last one's shape while off. Hybrid chat takes
                        // effect in fullscreen, which Compatibility View
                        // doesn't have, so it isn't offered there. (Phone only,
                        // as this whole top bar is: TV has its own layout.)
                        Box {
                            var chatMenu by remember { mutableStateOf(false) }
                            // Left on from before Compatibility View, it's
                            // shown as off there, where there's no Hybrid.
                            val hybridHere = hybridChatOn && !webMode
                            IconButton(onClick = { chatMenu = true }, modifier = TopBarButton) {
                                ChatModeMark(
                                    triangle = hybridHere || (!chatOverlayOn && lastChatModeHybrid),
                                    filled = chatOverlayOn || hybridHere,
                                    modifier = Modifier.semantics {
                                        contentDescription = when {
                                            hybridHere -> "Chat over the video: hybrid"
                                            chatOverlayOn -> "Chat over the video: Nico"
                                            else -> "Chat over the video: off"
                                        }
                                    }
                                )
                            }
                            DropdownMenu(expanded = chatMenu, onDismissRequest = { chatMenu = false }) {
                                ChatModeItem("Off", selected = !chatOverlayOn && !hybridHere, mark = null) {
                                    chatOverlayOn = false
                                    hybridChatOn = false
                                    chatMenu = false
                                }
                                ChatModeItem("Nico", selected = chatOverlayOn, mark = { ChatModeMark(triangle = false, filled = true) }) {
                                    chatOverlayOn = true
                                    hybridChatOn = false
                                    lastChatModeHybrid = false
                                    chatMenu = false
                                }
                                if (!webMode) {
                                    ChatModeItem("Hybrid", selected = hybridChatOn, mark = { ChatModeMark(triangle = true, filled = true) }) {
                                        hybridChatOn = true
                                        chatOverlayOn = false
                                        lastChatModeHybrid = true
                                        chatMenu = false
                                    }
                                }
                            }
                        }
                        // Favourite and lights down are in here, with
                        // Compatibility (ChannelOptionsSheet).
                        IconButton(onClick = { showModeSheet = true }, modifier = TopBarButton) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Channel options")
                        }
                    }
                }
            )
        },
        bottomBar = {
            // Scaffold reserves this bar's full height in the content padding
            // (see `) { padding -> ... }` below) at all times — it has no
            // idea the keyboard is up, so that reservation doesn't go away
            // just because the keyboard is now physically drawn on top of
            // this bar and it can't actually be seen or touched. Left alone,
            // that left ChatPanel's message row imePadding()-ing itself up
            // ABOVE an already-reserved-but-invisible PanelBar, i.e. a gap
            // between the input row and the keyboard exactly PanelBar's
            // height tall. Not drawing it at all while the keyboard is
            // visible removes the reservation instead of trying to patch
            // around it — nobody's reaching Playlist/Users/Poll while
            // actively typing anyway, and it reappears the instant the
            // keyboard is dismissed.
            if (!WindowInsets.isImeVisible) {
                PanelBar(
                    barInsets = barInsets,
                    userCount = state.userCount,
                    playlistCount = state.playlist.size,
                    // Or for a moderator, to open one.
                    pollOpen = state.poll != null || state.liveMod.polls,
                    pollClosed = state.poll?.closed == true,
                    onOpen = { openPanel = it }
                )
            }
        },
        // Scaffold's own default (WindowInsets.systemBars) reserves bottom
        // navigation-bar space in `padding` below UNCONDITIONALLY — on top of
        // whatever bottomBar's actual height is, not instead of it. Hiding
        // PanelBar while the keyboard is up (above) got rid of ITS
        // reservation, but this default was still separately reserving the
        // nav bar's own height underneath that, which is exactly what was
        // left of the gap between the input row and the keyboard. The bottom
        // edge doesn't need Scaffold's help here at all: PanelBar already
        // pads itself for the nav bar when it's visible (see PanelBar), and
        // ChatPanel's input row already pads itself for the keyboard
        // (imePadding, see ChatPanel) — so Scaffold is left with just the top
        // status bar and the sides, which are the only insets nothing
        // downstream already owns. (barInsets rather than
        // WindowInsets.systemBars: see rememberSystemBarInsets.)
        contentWindowInsets = barInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { padding ->
        // Always the same Column: swapping in a different container when a
        // panel opens would make Compose see a structurally different
        // subtree and tear down and rebuild everything below it (the player,
        // its ExoPlayer instance, sync state) — opening Users or Playlist
        // would restart the video.
        Column(Modifier.fillMaxSize().padding(padding)) {

            // The fullscreen toggle fades out after a moment idle
            // (CONTROLS_AUTO_HIDE_MS) and back in the instant the player is
            // touched, like the true-fullscreen controls below — left up, a
            // bare white icon reads as a stray white square over the video.
            var windowedControlsVisible by remember { mutableStateOf(true) }
            LaunchedEffect(windowedControlsVisible, webMode) {
                if (windowedControlsVisible && !webMode) {
                    delay(CONTROLS_AUTO_HIDE_MS.milliseconds)
                    windowedControlsVisible = false
                }
            }

            Box(
                Modifier.fillMaxWidth()
                    .then(
                        // The page takes all the room there is (it has its own
                        // chat), and stops at the keyboard, so the page's own
                        // message box stays in sight while it's typed in.
                        if (webMode) Modifier.weight(1f).imePadding()
                        else Modifier.aspectRatio(16f / 9f)
                    )
                    .onGloballyPositioned { videoInRoot = it.boundsInRoot() }
                    .background(Color.Black)
                    .then(
                        if (webMode) Modifier else Modifier.pointerInput(Unit) {
                            // Only observing, never consuming: the native
                            // ExoPlayer controller underneath still needs
                            // every one of these touches for its own
                            // play/pause/seek handling. This just also
                            // notices "the player was touched" so the
                            // fullscreen button can reappear.
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                windowedControlsVisible = true
                            }
                        }
                    )
            ) {
                if (webMode) {
                    // Compatibility View is the whole CyTube page again, not a
                    // player surface. It owns the channel entirely while it is up.
                    // Left running when the app goes to the background,
                    // like the other players. Once the saved login has been
                    // looked up (see rememberSavedLogin).
                    val login = rememberSavedLogin()
                    if (login != null) {
                        WebCompatView(
                            baseUrl = Graph.BASE_URL,
                            channel = channel,
                            authCookie = login.cookie,
                            loginRemembered = login.remembered,
                            reloadKey = webReloads,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    playerContent()
                    // The Niconico comments over this video are drawn by
                    // the Box around the Scaffold, above lights down's dark
                    // layer: see there.
                    // Top-right, not bottom-right: Media3's own PlayerView
                    // draws its settings/gear control in the bottom corner,
                    // and the two would sit right on top of each other.
                    WindowedFullscreenButton(
                        visible = windowedControlsVisible,
                        onClick = { fullscreen = true },
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }
            }

            // In Compatibility View the page shows all of this itself, and
            // ours stopped updating when its connection was closed for the
            // page's (see ChannelViewModel.setMode): only the page is shown.
            if (!webMode) state.media?.let { NowPlayingBar(it.title, state.leader) }

            if (!webMode && state.motd.isNotBlank()) {
                MotdSection(
                    html = state.motd,
                    emotes = state.emotes,
                    expanded = state.motdExpanded,
                    onToggle = vm::toggleMotd,
                    // Tucked up under the title it belongs with, rather than
                    // floating halfway between the title and the chat.
                    underTitle = state.media != null
                )
            }

            state.kicked?.let { reason ->
                DisconnectedNotice(reason = reason, onRetry = vm::retry, onBack = onBack)
            }

            // In portrait the chat gets whatever is left below the video, which
            // is the panel people actually keep open. Its animated emotes hold
            // still while the lights are down: behind the dark layer, moving
            // them would only cost battery. Not in Compatibility View, whose
            // page has its own chat (see above).
            if (!webMode) CompositionLocalProvider(LocalEmotesStill provides lightsAreDown) {
            ChatPanel(
                // Read here, so new chat recomposes the chat alone (see
                // [state] at the top).
                messages = messages.value,
                canSend = state.connection == ConnectionState.CONNECTED,
                disabledHint = chatUnavailableHint(state.connection),
                showEmotes = state.showEmotes,
                emotes = state.emotes,
                onSend = onSendChat,
                highlightName = state.localUser,
                // PMs need a name to send as (guests count, once joined).
                onStartPm = if (state.localUser != null) onStartPm else null,
                pmTarget = state.pmTarget,
                onCancelPm = onCancelPm,
                chatFilter = state.chatFilters.messages,
                nameFlairs = state.nameFlairs,
                // Snow, with channel backgrounds on in Settings.
                snowfall = state.snowfall.takeIf { state.fallingEffects },
                drinkCount = state.drinkCount,
                nameColors = state.nameColors,
                groupMessages = state.groupChat,
                sentChat = if (state.messageRecall) state.sentChat else SentChat.EMPTY,
                recentEmotes = state.recentEmotes,
                coolingDown = state.chatCoolingDown,
                box = chatBox,
                modifier = Modifier.weight(1f)
            )
            }
        }
    }
    // Sync off: a soft amber glow just under the video (see drawSyncOffGlow),
    // fading in and out as sync is switched. Drawn over the page, so it takes
    // no room and nothing moves for it; before lights down's dark layer
    // below, so it goes down with everything else.
    val syncOffGlow = animateFloatAsState(
        targetValue = if (!state.syncEnabled && !webMode) 1f else 0f,
        animationSpec = tween(SYNC_OFF_GLOW_FADE_MS),
        label = "syncOffGlow"
    )
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            drawSyncOffGlow(videoInRoot.translate(-screenInRoot), syncOffGlow.value)
        }
    )
    // Lights down's dark layer, over everything but the video: plain
    // black. Black rather than grey, so an OLED screen switches those pixels
    // off. The status and navigation bars' backgrounds are the app's, so
    // they dim too; their icons are the system's.
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val dim = dimAnimation.value
            if (dim <= 0f) return@drawBehind
            val wash = Color.Black.copy(alpha = dim)
            val video = videoInRoot.translate(-screenInRoot)
            // Not laid out yet (a frame, coming back from fullscreen):
            // nothing rather than dimming the video with everything.
            if (video.isEmpty) return@drawBehind
            // Above, below, left and right of the video.
            drawRect(wash, Offset.Zero, Size(size.width, video.top))
            drawRect(wash, Offset(0f, video.bottom), Size(size.width, size.height - video.bottom))
            drawRect(wash, Offset(0f, video.top), Size(video.left, video.height))
            drawRect(wash, Offset(video.right, video.top), Size(size.width - video.right, video.height))
        }
    )
    // The Niconico comments flying across the video, placed exactly over it.
    // Here rather than inside the video's own Box so they're drawn above the
    // dark layer: a comment in the bottom lane (a tall emote, say) runs a
    // little past the video's edge, and that part was being dimmed. Same
    // switch and remembered comment state as the fullscreen player's (see
    // chatOverlayOn/nekoState above).
    if (chatOverlayOn && !webMode) {
        Box(
            Modifier.layout { measurable, constraints ->
                val video = videoInRoot.translate(-screenInRoot)
                if (video.isEmpty) return@layout layout(0, 0) {}
                val placeable = measurable.measure(
                    Constraints.fixed(video.width.roundToInt(), video.height.roundToInt())
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(video.left.roundToInt(), video.top.roundToInt())
                }
            }
        ) {
            WithMessages(messages) { msgs ->
                NekoChatOverlay(
                    messages = msgs,
                    showEmotes = state.showEmotes,
                    emotes = state.emotes,
                    state = nekoState,
                    emotesOnly = state.nicoEmotesOnly,
                    textOnly = state.nicoTextOnly,
                    emoteOpacity = state.nicoEmoteOpacity,
                    speed = state.nicoSpeed
                )
            }
        }
    }
    }

    // ---- overlays ----

    openPanel?.let { panel ->
        ModalBottomSheet(onDismissRequest = { openPanel = null }, properties = ChannelSheetProperties) {
            when (panel) {
                Panel.PLAYLIST -> PlaylistPanel(
                    items = state.playlist,
                    currentUid = state.currentUid,
                    // The channel's own permissions, as the server checks them.
                    canJump = state.canJump,
                    canDelete = state.canDelete,
                    onJumpTo = onJumpTo,
                    onDelete = onDeleteItem,
                    syncEnabled = state.syncEnabled,
                    personalPickUid = state.personalPickUid,
                    onPersonalPick = onPersonalPick,
                    onSyncChange = onSyncChange,
                    // Phone only: TV has its own playlist view and returns
                    // before this layout (a text box here would be a D-pad
                    // trap there, like the search box once was).
                    canAdd = state.canQueue,
                    canAddNext = state.canQueueNext,
                    queueStatus = state.queueStatus,
                    onAddLink = onQueueLink,
                    // As a moderator, as the channel's permissions allow.
                    mod = state.liveMod,
                    locked = state.playlistLocked,
                    onEdit = vm::editPlaylist,
                    modifier = Modifier.fillMaxHeight(0.8f)
                )
                Panel.USERS -> UsersPanel(
                    users = state.users,
                    nameColors = state.nameColors,
                    colorFilter = state.chatFilters.userList,
                    userListFlairs = state.userListFlairs,
                    localName = state.localUser,
                    onStartPm = if (state.localUser != null) {
                        { name -> onStartPm(name); openPanel = null }
                    } else null,
                    // Works signed in or not: it's only on this device.
                    ignored = state.ignored,
                    onToggleIgnore = onToggleIgnore,
                    mod = state.liveMod,
                    myRank = state.localRank,
                    leader = state.leader,
                    onModerate = vm::moderate,
                    modifier = Modifier.fillMaxHeight(0.8f)
                )
                Panel.POLL -> PollPanel(
                    poll = state.poll,
                    myVote = state.myPollVote,
                    onVote = vm::votePoll,
                    canVote = state.canVotePoll,
                    onDismiss = { vm.dismissPoll(); openPanel = null },
                    emotes = state.emotes,
                    showEmotes = state.showEmotes,
                    canControl = state.liveMod.polls,
                    onEndPoll = vm::closePoll,
                    onOpenPoll = vm::openPoll,
                    modifier = Modifier.fillMaxHeight(0.8f)
                )
            }
        }
    }

    // A channel setting a moderator has open (see ModerationSection).
    var modDialog by remember { mutableStateOf<ModDialog?>(null) }
    if (showModeSheet) {
        ChannelOptionsSheet(
            current = state.effectiveMode,
            backendNote = backendNote(state),
            isFavourite = state.isFavourite,
            onToggleFavourite = vm::toggleFavourite,
            // Not in Compatibility View, which has no video of its own to
            // dim around.
            lightsDown = if (webMode) null else lightsDown,
            onToggleLightsDown = {
                lightsDown = !lightsDown
                // The tap that opened this counted as bringing the lights
                // up for a few seconds (see the Box around the Scaffold);
                // cancelled, so they go down or up at once.
                peeks = 0
                fadeFromTouch = false
                peeking = false
            },
            // A moderator's own switches: moderators and up.
            modHat = state.modHat.takeIf { state.localRank >= Ranks.MODERATOR },
            onModHat = vm::setModHat,
            shadowChat = state.showShadowChat.takeIf { state.localRank >= Ranks.MODERATOR },
            onShadowChat = vm::setShowShadowChat,
            onChannelOptions = if (state.liveMod.options) {
                { showModeSheet = false; modDialog = ModDialog.OPTIONS }
            } else null,
            onClearChat = if (state.liveMod.clearChat) vm::clearChat else null,
            onEditNotice = if (state.liveMod.motd) {
                { showModeSheet = false; modDialog = ModDialog.NOTICE }
            } else null,
            onRanks = if (state.liveMod.ranks) {
                { showModeSheet = false; vm.requestChannelRanks(); modDialog = ModDialog.RANKS }
            } else null,
            onBanList = if (state.liveMod.ban) {
                { showModeSheet = false; vm.requestBanList(); modDialog = ModDialog.BANS }
            } else null,
            onSelect = { vm.setMode(it); showModeSheet = false },
            onDismiss = { showModeSheet = false }
        )
    }
    when (modDialog) {
        ModDialog.OPTIONS -> ChannelOptionsDialog(
            state.channelOptions, state.liveMod.adminOptions,
            onSave = vm::saveChannelOptions, onDismiss = { modDialog = null }
        )
        ModDialog.NOTICE -> EditNoticeDialog(
            state.motd, onSave = { vm.setMotd(it); modDialog = null }, onDismiss = { modDialog = null }
        )
        ModDialog.RANKS -> RanksDialog(
            state.channelRanks, state.localRank, onSetRank = vm::setChannelRank, onDismiss = { modDialog = null }
        )
        ModDialog.BANS -> BanListDialog(state.banList, onUnban = vm::unban, onDismiss = { modDialog = null })
        null -> Unit
    }

    PlaybackDialogs(
        compatOffer = state.compatOffer,
        needsPassword = state.needsPassword,
        passwordWasWrong = state.passwordWasWrong,
        playbackOffer = state.playbackOffer,
        vm = vm,
        passwordDraft = passwordDraft,
        onPasswordDraftChange = { passwordDraft = it },
        onBack = onBack
    )
    }
}

/**
 * The three dialogs that can interrupt joining or watching a channel —
 * a password prompt, and the two "native playback didn't work, try
 * WebView?" offers. Shared by the phone Scaffold path and the isTv branch
 * (which returns before reaching the Scaffold), so a TV user also gets the
 * password prompt and the fallback offers, without two copies to keep in
 * sync by hand.
 */
@Composable
private fun PlaybackDialogs(
    compatOffer: String?,
    needsPassword: Boolean,
    passwordWasWrong: Boolean,
    playbackOffer: String?,
    vm: ChannelViewModel,
    passwordDraft: String,
    onPasswordDraftChange: (String) -> Unit,
    onBack: () -> Unit,
    /** One of the offers was taken up. */
    onWebView: () -> Unit = {}
) {
    // Only shown when there's no single-video fallback to try instead —
    // ChannelViewModel.reportPlaybackFailure switches straight to EMBED with
    // no prompt whenever one exists, since that swap keeps chat, playlist,
    // sync, fullscreen and the Nico overlay all working exactly as they were
    // a moment ago. This dialog is for the case that actually costs
    // something: dropping the native socket for the whole CyTube page.
    playbackOffer?.let { reason ->
        AlertDialog(
            onDismissRequest = vm::declinePlaybackOffer,
            title = { Text("Playback isn't working natively") },
            text = { Text("Try WebView?\n\n$reason") },
            confirmButton = {
                TextButton(onClick = { vm.acceptWebPlayback(); onWebView() }) { Text("Try WebView") }
            },
            dismissButton = {
                TextButton(onClick = vm::declinePlaybackOffer) { Text("Cancel") }
            }
        )
    }

    compatOffer?.let { reason ->
        AlertDialog(
            onDismissRequest = vm::declineCompatOffer,
            title = { Text("Can't play natively") },
            text = { Text("$reason. Try WebView?") },
            confirmButton = {
                TextButton(onClick = { vm.acceptCompatOffer(); onWebView() }) { Text("Try WebView") }
            },
            dismissButton = {
                TextButton(onClick = vm::declineCompatOffer) { Text("Not now") }
            }
        )
    }

    if (needsPassword) {
        fun join() {
            vm.submitPassword(passwordDraft)
            onPasswordDraftChange("")
        }
        AlertDialog(
            onDismissRequest = onBack,
            title = { Text("Channel password") },
            text = {
                Column {
                    if (passwordWasWrong) {
                        Text(
                            "That password was not accepted.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = passwordDraft,
                        onValueChange = onPasswordDraftChange,
                        singleLine = true,
                        label = { Text("Password") },
                        // Shown as it's typed, but not for the keyboard to
                        // correct, or to learn.
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { join() })
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { join() }) { Text("Join") }
            },
            dismissButton = { TextButton(onClick = onBack) { Text("Leave") } }
        )
    }
}

@Composable
private fun WindowedFullscreenButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        IconButton(onClick = onClick, modifier = Modifier.padding(8.dp)) {
            Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen", tint = Color.White)
        }
    }
}

@Composable
private fun ConnectionLine(state: ChannelUiState) {
    val (text, color) = when {
        // The page is connected by itself; "Disconnected" (ours, closed
        // for it) would read as something wrong.
        state.player == MediaTypes.Player.WEB ->
            "Compatibility View" to MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
        else -> when (state.connection) {
            ConnectionState.CONNECTED ->
                (state.statusMessage ?: "${state.userCount} connected") to
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            ConnectionState.CONNECTING -> "Connecting…" to MaterialTheme.colorScheme.onSurfaceVariant
            ConnectionState.RECONNECTING -> "Reconnecting…" to MaterialTheme.colorScheme.tertiary
            ConnectionState.DISCONNECTED -> "Disconnected" to MaterialTheme.colorScheme.error
            ConnectionState.FAILED -> (state.statusMessage ?: "Could not connect") to MaterialTheme.colorScheme.error
        }
    }
    Text(text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
}

/** What the chat box says while it can't send: why, rather than "Log in to
 *  chat", which was shown for every reason (reconnecting while logged in,
 *  say) and isn't one at all — a guest can chat. */
private fun chatUnavailableHint(connection: ConnectionState): String = when (connection) {
    ConnectionState.CONNECTING -> "Connecting…"
    ConnectionState.RECONNECTING -> "Reconnecting…"
    else -> "Not connected"
}

/** This state without its chat (the messages, the unread PMs): what
 *  ChannelScreen's `state` holds, so new chat doesn't change it. */
private fun ChannelUiState.withoutChat(): ChannelUiState =
    if (messages.isEmpty() && unreadPm == null) this else copy(messages = persistentListOf(), unreadPm = null)

/**
 * Reads [messages] here, in a scope of its own, and hands them to
 * [content]: new chat then recomposes [content] alone, not the screen around
 * it (see ChannelScreen's `state`).
 */
@Composable
private fun WithMessages(
    messages: State<PersistentList<ChatMessage>>,
    content: @Composable (PersistentList<ChatMessage>) -> Unit
) {
    content(messages.value)
}

/** The saved login as Compatibility View needs it: its cookie, or null
 *  for none, and whether it's kept for the next run too ("Stay signed in"). */
private class SavedLogin(val cookie: String?, val remembered: Boolean)

/**
 * The saved login, looked up off the main thread: the first Graph.auth()
 * call opens the Keystore, and the first savedSession() decrypts what's
 * saved (see Graph.auth), and on a cold start straight into a channel kept
 * in Compatibility View, this can be the first of both. Null until it's
 * known; the page waits for it, as it hands the cookie to WebView once, as
 * it opens, and would otherwise open logged out.
 *
 * It also waits for the app's check of what an earlier run left in WebView
 * (WebViewLogin.startCheck), so that check can't take away the login given
 * here; and with no login, one the app gave WebView before is taken out, so
 * the page shows logged out, as the app does.
 */
@Composable
private fun rememberSavedLogin(): SavedLogin? {
    val context = LocalContext.current
    val login by produceState<SavedLogin?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            WebViewLogin.awaitCheck()
            val auth = Graph.auth(context)
            val session = auth.savedSession()
            if (session == null) WebViewLogin.forgetGiven(context, Graph.BASE_URL)
            SavedLogin(session?.authCookie, remembered = session != null && auth.isRemembered(session))
        }
    }
    return login
}

/**
 * The channel's picture (its background, else its notice's: see
 * ChannelHeader) behind the top of the phone layout: the strip from the top
 * of the screen down to [heightPx], the top of the video, behind the status
 * bar and the channel name and buttons.
 *
 * Framed without stretching: a picture is cropped to fill, keeping the
 * part its CSS's background-position names (a banner's right end, say), or
 * where the CSS doesn't say, the part with the most going on (see
 * PictureDetail: the rock rather than the empty sky above it); a small one
 * that repeats (a pattern) is tiled at its own size instead of being blown
 * up, as on the website, where a CSS pixel is about a dp. Drawn as faint as
 * the channel draws it (a background layer at 40% stays at 40%), keeping
 * pixel art's hard edges where the channel does, and shaded a little so the
 * text over it reads. A still picture: an animated one would only cost
 * battery behind everything. Nothing is drawn until it has loaded, so a
 * channel without one, or one whose picture fails, looks as before;
 * [onShown] says which picture is up (null for none), and [onBroken] which
 * one won't load at all (gone, or not a picture), for the next to be tried.
 */
@Composable
private fun ChannelBackdrop(
    backdrop: ChannelBackground?,
    heightPx: Int,
    onShown: (String?) -> Unit,
    onBroken: (String) -> Unit
) {
    if (backdrop == null) {
        LaunchedEffect(Unit) { onShown(null) }
        return
    }
    val context = LocalContext.current
    val localDensity = LocalDensity.current
    // Decoded no wider than the screen, which is as wide as the strip: a
    // huge photo is scaled down (quicker to decode), a pattern is kept at
    // its own size. Loading starts at once, not after the first layout.
    // (The window's width once it's laid out; the display's until then.)
    val windowWidth = LocalWindowInfo.current.containerSize.width
    val displayWidth = LocalResources.current.displayMetrics.widthPixels
    val screenWidthPx = if (windowWidth > 0) windowWidth else displayWidth
    val request = remember(backdrop.url, screenWidthPx) {
        ImageRequest.Builder(context)
            .data(backdrop.url)
            .decoderFactory(BitmapFactoryDecoder.Factory())
            .size(coil.size.Size(coil.size.Dimension(screenWidthPx), coil.size.Dimension.Undefined))
            // Never enlarged in decoding: drawing enlarges it, keeping pixel
            // art's edges where asked.
            .precision(Precision.INEXACT)
            // Its pixels are read, to see where its detail is.
            .allowHardware(false)
            .build()
    }
    val painter = rememberAsyncImagePainter(request)
    // Not a dropped connection (IOException) or a server having a bad
    // moment (5xx), which say nothing about the picture: a 404, or something
    // that isn't a picture.
    val failure = (painter.state as? AsyncImagePainter.State.Error)?.result?.throwable
    LaunchedEffect(failure) {
        val passing = failure is java.io.IOException ||
            (failure is coil.network.HttpException && failure.response.code >= 500)
        if (failure != null && !passing) onBroken(backdrop.url)
    }
    val image = (painter.state as? AsyncImagePainter.State.Success)?.result?.drawable
        .let { it as? BitmapDrawable }?.bitmap
    val bitmap = remember(image) { image?.asImageBitmap() }
    // Where its detail is, worked out once, before it's shown, so the crop
    // doesn't jump; framed is true once that's done (or has failed).
    var detail by remember(image) { mutableStateOf<PictureDetail?>(null) }
    var framed by remember(image) { mutableStateOf(false) }
    LaunchedEffect(image) {
        if (image == null) return@LaunchedEffect
        detail = withContext(Dispatchers.Default) { PictureDetail.of(image) }
        framed = true
    }
    val ready = bitmap != null && framed
    LaunchedEffect(ready) { onShown(if (ready) backdrop.url else null) }
    // From the cache (any visit after the first), it's simply there; only a
    // first download fades in, rather than popping.
    val downloaded = (painter.state as? AsyncImagePainter.State.Success)?.result?.dataSource == DataSource.NETWORK
    val appear by animateFloatAsState(
        if (ready) 1f else 0f,
        if (downloaded) tween(BACKDROP_APPEAR_MS) else snap(),
        label = "backdrop"
    )
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(with(localDensity) { heightPx.coerceAtLeast(0).toDp() })
            .clipToBounds()
            .drawBehind {
                if (size.height <= 0f) return@drawBehind
                val picture = bitmap?.takeIf { ready } ?: return@drawBehind
                val alpha = backdrop.opacity * appear
                val quality = if (backdrop.pixelated) FilterQuality.None else DrawScope.DefaultFilterQuality
                // Its size as the website draws it: a CSS pixel is about a dp.
                val tileW = picture.width * density
                val tileH = picture.height * density
                val tiles = ceil(size.width / tileW) * ceil(size.height / tileH)
                if (backdrop.repeat && (tileW < size.width || tileH < size.height) && tiles <= MAX_BACKDROP_TILES) {
                    drawTiled(picture, tileW, tileH, alpha, quality)
                } else {
                    drawCropped(picture, backdrop.alignX, backdrop.alignY, detail, alpha, quality)
                }
                drawRect(Color.Black.copy(alpha = BACKDROP_SHADE * alpha))
            }
    )
}

/** [image] scaled to fill this area without stretching, cropped to the part
 *  [alignX]/[alignY] name (-1 the left or top edge, 1 the right or bottom),
 *  or on an axis they leave null, the part [detail] says is busiest (the
 *  middle, without it or when nothing stands out). */
private fun DrawScope.drawCropped(
    image: ImageBitmap,
    alignX: Float?,
    alignY: Float?,
    detail: PictureDetail?,
    alpha: Float,
    quality: FilterQuality
) {
    val scale = maxOf(size.width / image.width, size.height / image.height)
    val srcW = (size.width / scale).roundToInt().coerceIn(1, image.width)
    val srcH = (size.height / scale).roundToInt().coerceIn(1, image.height)
    val srcX = cropStart(image.width, srcW, alignX, detail?.cols)
    val srcY = cropStart(image.height, srcH, alignY, detail?.rows)
    drawImage(
        image,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(srcW, srcH),
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        alpha = alpha,
        filterQuality = quality
    )
}

/** Where along a side [length] long a crop [kept] long starts: at [align]
 *  (-1 to 1) when given, else over the busiest part of [energy], else in
 *  the middle. */
private fun cropStart(length: Int, kept: Int, align: Float?, energy: FloatArray?): Int {
    val spare = length - kept
    if (spare <= 0) return 0
    val start = when {
        align != null -> spare * (align + 1f) / 2f
        else -> energy?.let { bestWindowStart(it, kept.toFloat() / length) }?.let { it * length } ?: (spare / 2f)
    }
    return start.roundToInt().coerceIn(0, spare)
}

/** [image] repeated across this area from its top left, each [tileW] by [tileH]. */
private fun DrawScope.drawTiled(image: ImageBitmap, tileW: Float, tileH: Float, alpha: Float, quality: FilterQuality) {
    val tile = IntSize(ceil(tileW).toInt(), ceil(tileH).toInt())
    var y = 0f
    while (y < size.height) {
        var x = 0f
        while (x < size.width) {
            drawImage(image, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = tile, alpha = alpha, filterQuality = quality)
            x += tileW
        }
        y += tileH
    }
}

/** How much black shades the channel's picture, so text over it reads;
 *  times the picture's own opacity (a faint one needs less). */
private const val BACKDROP_SHADE = 0.45f

/** How long the channel's picture takes to fade in after a first download. */
private const val BACKDROP_APPEAR_MS = 200

/** A pattern needing more tiles than this (a thin gradient strip, say) is
 *  drawn stretched across instead, as it would look repeated anyway. */
private const val MAX_BACKDROP_TILES = 256

/**
 * Channel MOTD, collapsed to a single tappable line. The MOTD is HTML from the
 * channel, so it goes through the same renderer chat uses — except emotes are
 * discarded outright (channels sometimes pad the notice with them as
 * decoration, which just spams a small text block) and, when expanded, the
 * text scrolls and its links open in the phone's browser like chat links do.
 */
@Composable
private fun MotdSection(
    html: String,
    emotes: EmoteSet,
    expanded: Boolean,
    onToggle: () -> Unit,
    underTitle: Boolean = false
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (underTitle) Modifier.pullUp() else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = if (underTitle) 0.dp else 6.dp, bottom = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle)
        ) {
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Hide channel notice" else "Show channel notice",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "Channel notice",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expanded) {
            // Only drawn once it's opened: the whole notice (emote codes and
            // all) parsed on the main thread, as the channel opens and again
            // with every change to its emotes, for a notice most people
            // leave closed.
            val rendered = remember(html, emotes, linkColor) {
                ChatHtml.render(
                    html, greentext = false, linkColor = linkColor,
                    showImages = false, emotes = emotes, dropImages = true
                )
            }
            Spacer(Modifier.height(6.dp))
            var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
            Text(
                animatedChatText(rendered.text, rendered.textFx),
                style = MaterialTheme.typography.bodySmall,
                onTextLayout = { layout = it },
                modifier = Modifier
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState())
                    .pointerInput(rendered.text) {
                        detectTapGestures { pos ->
                            val l = layout ?: return@detectTapGestures
                            val offset = l.getOffsetForPosition(pos)
                            ChatHtml.linkAt(rendered.text, offset)?.let { url ->
                                openInBrowser(context, url)
                            }
                        }
                    }
            )
        }
    }
}

/** How far the channel notice tucks up into the title row's bottom
 *  padding (see MotdSection), so it reads as part of the title. */
private val NOTICE_PULL_UP = 4.dp

/** Touch size of the top bar's action buttons, down from the usual 48dp
 *  (see the TopAppBar actions): narrower than tall, to sit closer. */
private val TOP_BAR_BUTTON_SIZE = 36.dp
private val TopBarButton = Modifier.size(width = TOP_BAR_BUTTON_SIZE, height = 40.dp)

/** Draws this [NOTICE_PULL_UP] higher and gives that space back below it,
 *  unlike offset(), which moves the drawing but leaves a gap where it was. */
private fun Modifier.pullUp(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val up = NOTICE_PULL_UP.roundToPx().coerceAtMost(placeable.height)
    layout(placeable.width, placeable.height - up) { placeable.place(0, -up) }
}

@Composable
private fun NowPlayingBar(title: String, leader: String?) {
    Row(
        // Closer to what's above (the video) than to the chat
        // below, so the title reads as the video's caption; the channel
        // notice tucks in right under it (see MotdSection).
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        leader?.let {
            AssistChip(onClick = {}, label = { Text("Leader: $it", maxLines = 1) })
        }
    }
}

/**
 * Subtitles, in the top bar left of the mute toggle, only when the item has
 * some. Filled when showing, outlined when not, like the chat button's
 * mark. With one track a tap switches it on and off; with several, a tap
 * opens a menu to pick one (or Off). The choice carries on to later items.
 */
@Composable
private fun SubtitleButton(options: SubtitleOptions, onSelect: (Int?, String) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    // The list the menu was opened on, so what it shows and what a pick
    // applies to are the same item's, even as the next item loads; and the
    // menu closes when that happens rather than switching under the finger.
    var menuOptions by remember { mutableStateOf(options) }
    LaunchedEffect(options.key) { if (options.key != menuOptions.key) menuOpen = false }
    Box {
        IconButton(
            onClick = {
                when {
                    options.names.size > 1 -> { menuOptions = options; menuOpen = true }
                    options.showing -> onSelect(null, options.key)
                    else -> onSelect(0, options.key)
                }
            },
            modifier = TopBarButton.semantics {
                contentDescription = when {
                    options.names.size > 1 -> "Subtitles"
                    options.showing -> "Turn off subtitles"
                    else -> "Turn on subtitles"
                }
            }
        ) {
            Icon(
                if (options.showing) Icons.Default.ClosedCaption else Icons.Outlined.ClosedCaption,
                contentDescription = null
            )
        }
        SubtitleMenu(
            expanded = menuOpen,
            options = menuOptions,
            onDismiss = { menuOpen = false },
            onSelect = onSelect
        )
    }
}

/**
 * The CC button's track menu: Off, then each track, the one showing
 * ticked. [options] is the list the menu was opened on (see SubtitleButton).
 * With [focusCurrent] (TV), the ticked entry takes focus as it opens, so
 * the remote starts from what's showing rather than from nothing, and the
 * focused entry is clearly highlighted: Material's own focus tint is too
 * faint to follow from across a room.
 */
@Composable
private fun SubtitleMenu(
    expanded: Boolean,
    options: SubtitleOptions,
    onDismiss: () -> Unit,
    onSelect: (Int?, String) -> Unit,
    focusCurrent: Boolean = false
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val current = remember { FocusRequester() }
        // -1 for Off, else the track's index.
        var focusedEntry by remember { mutableStateOf<Int?>(null) }
        val highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        fun entry(index: Int, isCurrent: Boolean): Modifier {
            val base = if (isCurrent) Modifier.focusRequester(current) else Modifier
            if (!focusCurrent) return base
            return base
                .onFocusChanged { if (it.isFocused) focusedEntry = index else if (focusedEntry == index) focusedEntry = null }
                .background(if (focusedEntry == index) highlight else Color.Transparent)
        }
        if (focusCurrent) {
            LaunchedEffect(Unit) {
                // A frame for the popup to be laid out and focusable.
                withFrameNanos { }
                runCatching { current.requestFocus() }
            }
        }
        DropdownMenuItem(
            text = { Text("Off") },
            trailingIcon = { if (!options.showing) Icon(Icons.Default.Check, contentDescription = null) },
            onClick = { onDismiss(); onSelect(null, options.key) },
            modifier = entry(-1, isCurrent = !options.showing)
        )
        options.names.forEachIndexed { i, name ->
            DropdownMenuItem(
                text = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = { if (options.selected == i) Icon(Icons.Default.Check, contentDescription = null) },
                onClick = { onDismiss(); onSelect(i, options.key) },
                modifier = entry(i, isCurrent = options.selected == i)
            )
        }
    }
}

/**
 * Vote to skip, leftmost in the top bar.
 * Only there when the channel allows it and our rank may vote (and not on a
 * personal pick — the vote is on the channel's item). Once voted it stays,
 * dimmed, until the next video: the server counts one vote per video. While
 * a vote is running the count sits above the icon like a fraction ("2/5");
 * the server only sends that to ranks allowed to see it (moderators, by
 * default).
 */
@Composable
private fun VoteskipButton(voted: Boolean, tally: String?, onVote: () -> Unit) {
    IconButton(
        onClick = onVote,
        enabled = !voted,
        modifier = TopBarButton.semantics {
            contentDescription = when {
                voted && tally != null -> "Voted to skip, $tally"
                voted -> "Voted to skip"
                tally != null -> "Vote to skip this video, $tally"
                else -> "Vote to skip this video"
            }
        }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (tally != null) {
                Text(
                    tally,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                    maxLines = 1
                )
            }
            Icon(
                Icons.Default.SkipNext,
                contentDescription = null,
                modifier = Modifier.size(if (tally != null) 18.dp else 24.dp)
            )
        }
    }
}

/**
 * A standard NavigationBar reserves ~80dp for what is really just three
 * text-only buttons — most of that height is padding a label never needs.
 * This slim custom row is 40dp tall (Material's compact touch size), giving
 * noticeably more of a phone screen back to chat; each button's touch area
 * still reaches Android's 48dp floor, spilling a little past the row. Fire TV never calls this at all (see the isTv branch above),
 * so it only ever affects the touch UI.
 */
@Composable
private fun PanelBar(
    /** See rememberSystemBarInsets. */
    barInsets: WindowInsets,
    userCount: Int,
    playlistCount: Int,
    pollOpen: Boolean,
    onOpen: (Panel) -> Unit,
    pollClosed: Boolean = false
) {
    // The stock NavigationBar this replaced pads itself for the system nav
    // bar automatically; a plain Surface doesn't, so on 3-button navigation
    // this row was sitting flush against the bottom edge and getting
    // covered by the triangle/circle/square buttons themselves. Padding by
    // the navigation bar (bottom and sides, like Material3's own
    // NavigationBar) reserves that space back.
    // The same grey as the page, with a hairline above, rather than a
    // raised slab of its own.
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.windowInsetsPadding(
            barInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
        )
    ) {
        Column {
            HorizontalDivider()
            // 40dp, Material's compact touch size: a little lower than the
            // usual 48dp, to give the chat that room.
            Row(Modifier.fillMaxWidth().height(40.dp)) {
                PanelBarButton("Playlist", if (playlistCount > 0) playlistCount else null, Modifier.weight(1f)) {
                    onOpen(Panel.PLAYLIST)
                }
                PanelBarButton("Users", userCount, Modifier.weight(1f)) {
                    onOpen(Panel.USERS)
                }
                // Only shown while there's a poll — running, or just closed
                // with its final results (until the next one or it's
                // dismissed) — or to a moderator, who can open one; the
                // same grey as the other two.
                if (pollOpen) {
                    PanelBarButton(
                        if (pollClosed) "Poll results" else "Poll",
                        count = null,
                        modifier = Modifier.weight(1f)
                    ) { onOpen(Panel.POLL) }
                }
            }
        }
    }
}

/** A tab label in the home page's label style: small, spaced-out capitals
 *  in grey, with its count a step fainter. */
@Composable
private fun PanelBarButton(
    label: String,
    count: Int?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val labelColor = colors.onSurfaceVariant
    val countColor = colors.onSurfaceVariant.copy(alpha = 0.6f)
    TextButton(
        onClick = onClick,
        modifier = modifier.fillMaxHeight(),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = labelColor)) { append(label.uppercase()) }
                if (count != null) {
                    withStyle(SpanStyle(color = countColor)) { append("  $count") }
                }
            },
            style = TextStyle(fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DisconnectedNotice(reason: String, onRetry: () -> Unit, onBack: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(reason, style = MaterialTheme.typography.bodyMedium)
            if (reason.contains("Duplicate", true)) {
                Text(
                    "This account is already in the channel somewhere else. " +
                        "Close the other session before rejoining.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRetry) { Text("Rejoin") }
                TextButton(onClick = onBack) { Text("Leave") }
            }
        }
    }
}

/**
 * The system bars around a sheet on the channel screen (the playlist, users
 * and poll panel, the emote picker, the compatibility sheet), as on the
 * screen itself: a dark clock and icons, light navigation buttons. A sheet
 * is a window of its own, which otherwise picks its own: the clock turned
 * white whenever one opened.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal val ChannelSheetProperties = ModalBottomSheetProperties(
    isAppearanceLightStatusBars = true,
    isAppearanceLightNavigationBars = false
)

/** The ⋮ in the channel's top bar: the channel's favourite and lights down
 *  switches (short, and first), then its compatibility mode. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelOptionsSheet(
    current: CompatMode,
    backendNote: String,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    /** Null where there's no lights down (Compatibility View). */
    lightsDown: Boolean?,
    onToggleLightsDown: () -> Unit,
    /** The moderation tools (see ModerationSection); each null where we
     *  may not use it. */
    modHat: Boolean?,
    onModHat: (Boolean) -> Unit,
    shadowChat: Boolean?,
    onShadowChat: (Boolean) -> Unit,
    onChannelOptions: (() -> Unit)?,
    onClearChat: (() -> Unit)?,
    onEditNotice: (() -> Unit)?,
    onRanks: (() -> Unit)?,
    onBanList: (() -> Unit)?,
    onSelect: (CompatMode) -> Unit,
    onDismiss: () -> Unit
) {
    // Open all the way, so Compatibility's choices are there without a drag
    // under the two switches; it scrolls where the screen's too short for it.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        properties = ChannelSheetProperties
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            OptionSwitch(
                icon = if (isFavourite) Icons.Default.Star else Icons.Outlined.StarBorder,
                label = "Favorite",
                checked = isFavourite,
                onToggle = onToggleFavourite
            )
            if (lightsDown != null) {
                OptionSwitch(
                    icon = if (lightsDown) Icons.Filled.Lightbulb else Icons.Outlined.LightbulbOutlined,
                    label = "Lights down",
                    checked = lightsDown,
                    onToggle = onToggleLightsDown
                )
            }
            ModerationSection(modHat, onModHat, shadowChat, onShadowChat, onChannelOptions, onEditNotice, onRanks, onBanList, onClearChat)
            Spacer(Modifier.height(12.dp))
            Text("Compatibility", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                backendNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            ModeOption(
                title = "Automatic",
                body = "Native player when the media allows it, the CyTube page when it does not.",
                selected = current == CompatMode.AUTOMATIC
            ) { onSelect(CompatMode.AUTOMATIC) }

            ModeOption(
                title = "Native",
                body = "Always use the app's own player. Media it cannot handle will not play.",
                selected = current == CompatMode.NATIVE
            ) { onSelect(CompatMode.NATIVE) }

            ModeOption(
                title = "Web",
                body = "Load the whole CyTube page. Everything comes from the site, not the app.",
                selected = current == CompatMode.WEB
            ) { onSelect(CompatMode.WEB) }
        }
    }
}

/** A switch in ChannelOptionsSheet: the whole row is the one switch. */
@Composable
internal fun OptionSwitch(icon: ImageVector, label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** One of the chat button's modes (the top bar): short, its mark first (so
 *  the names line up, Off has a blank in its place), ticked when it's on. */
@Composable
private fun ChatModeItem(label: String, selected: Boolean, mark: (@Composable () -> Unit)?, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = onClick,
        leadingIcon = { if (mark != null) mark() else Spacer(Modifier.size(20.dp)) },
        trailingIcon = if (selected) {
            { Icon(Icons.Default.Check, contentDescription = "On") }
        } else {
            null
        }
    )
}

/** The chat-over-video modes' marks, drawn by hand: Nico's a square, hybrid
 *  chat's a triangle (pointing up, as wide as the square, as near equilateral
 *  as that allows); filled when on, and outlined inside the edge when off, so
 *  both are the one size. Not a Material icon: CropSquare is the crop tool's
 *  corner frame, whose "filled" look is an outline too. */
@Composable
private fun ChatModeMark(triangle: Boolean, filled: Boolean, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val shape = Path().apply {
            if (triangle) {
                val h = size.width * 0.866f
                val top = (size.height - h) / 2
                moveTo(size.width / 2, top)
                lineTo(size.width, top + h)
                lineTo(0f, top + h)
                close()
            } else {
                addRect(Rect(Offset.Zero, size))
            }
        }
        if (filled) {
            drawPath(shape, color)
        } else {
            clipPath(shape) {
                drawPath(shape, color, style = Stroke(width = 4.dp.toPx()))
            }
        }
    }
}

@Composable
private fun ModeOption(title: String, body: String, selected: Boolean, onClick: () -> Unit) {
    // The whole row is the one choice, words and all, as the switches above
    // it are; the dot keeps the room it has when it takes the tap itself.
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.minimumInteractiveComponentSize())
        Column(Modifier.padding(start = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun backendNote(state: ChannelUiState): String {
    val media = state.media ?: return "Nothing is playing yet."
    val label = MediaTypes.label(media.type)
    return when (state.player) {
        MediaTypes.Player.NATIVE -> "Playing $label natively."
        MediaTypes.Player.YOUTUBE -> "Playing $label natively. If it won't play, it switches to YouTube's own player."
        MediaTypes.Player.GDRIVE -> "Playing $label natively via Google Drive."
        MediaTypes.Player.STREAMABLE -> "Playing $label natively via Streamable."
        MediaTypes.Player.PEERTUBE -> "Playing $label natively via PeerTube."
        MediaTypes.Player.EMBED ->
            "$label plays via the provider's own embed. Chat, playlist and sync stay native."
        MediaTypes.Player.WEB ->
            "$label needs Compatibility View. Chat and playlist come from the page."
        MediaTypes.Player.UNAVAILABLE ->
            "$label can't play natively. Choose Web mode below to load it."
    }
}

/**
 * TV's chat view, reached from fullscreen video with D-pad Down and left
 * with Up or Back (see the `isTv` branch above). This is deliberately NOT a
 * separate or simplified TV chat implementation — it wraps the exact same
 * ChatPanel the phone app uses for its own chat, with only the D-pad
 * plumbing added on top: filling the screen (a real view transition, not a
 * panel next to a still-visible video), treating Up as "back to fullscreen
 * video" from anywhere inside it via onPreviewKeyEvent, and a focusable,
 * D-pad-reachable Nico square in its TopAppBar (the phone has it as the Nico
 * mode of its chat button) — the same square, on or off, toggling the shared
 * chatOverlayOn state hoisted in ChannelScreen, just reachable without a
 * touchscreen.
 *
 * When the video has subtitles, the CC button sits left of Nico, as on the
 * phone, and left of that the vote to skip, when the channel takes one: they
 * form the top row, Left/Right move between them, and Up and Down behave the
 * same from any of them (see TvSubtitleButton, TvVoteskipButton).
 */
@Composable
private fun TvChatView(
    channel: String,
    connection: ConnectionState,
    emotes: EmoteSet,
    localUser: String?,
    messages: PersistentList<ChatMessage>,
    nameColors: NameColors,
    player: MediaTypes.Player,
    showEmotes: Boolean,
    subtitles: SubtitleOptions,
    /** The vote to skip; null when there's none to offer. */
    voteskip: Voteskip?,
    chatFilter: List<Float>?,
    nameFlairs: NameFlairs,
    onSendChat: (String) -> Unit,
    chatOverlayOn: Boolean,
    onToggleChatOverlay: () -> Unit,
    onSelectSubtitle: (Int?, String) -> Unit,
    onVoteSkip: () -> Unit,
    chatBox: ChatBoxState,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    /** See ChannelUiState.chatCoolingDown. */
    chatCoolingDown: Boolean = false
) {
    val nicoFocusRequester = remember { FocusRequester() }
    val ccFocusRequester = remember { FocusRequester() }
    val voteFocusRequester = remember { FocusRequester() }
    val chatInputFocusRequester = remember { FocusRequester() }
    var nicoFocused by remember { mutableStateOf(false) }
    var ccFocused by remember { mutableStateOf(false) }
    var voteFocused by remember { mutableStateOf(false) }
    val ccAvailable = subtitles.available &&
        player != MediaTypes.Player.WEB
    // Whether CC is where focus is (or its menu, opened from it): set when
    // it gains focus, cleared only when another stop does (Nico, the chat
    // bar, the vote), so that focus moving into the menu, or the button's
    // removal clearing focus, doesn't lose track of it. The vote's the same.
    //
    // The next video having no subtitles takes the CC button away. If it
    // had focus (or its menu did), focus goes to its neighbour Nico rather
    // than to nothing, which would leave the remote's next press dead.
    LaunchedEffect(ccAvailable) {
        if (!ccAvailable && ccFocused) {
            ccFocused = false
            runCatching { nicoFocusRequester.requestFocus() }
        }
    }
    // The vote's gone while it had focus (disconnected, say): the same, to
    // its own neighbour.
    LaunchedEffect(voteskip == null) {
        if (voteskip == null && voteFocused) {
            voteFocused = false
            runCatching { (if (ccAvailable) ccFocusRequester else nicoFocusRequester).requestFocus() }
        }
    }
    // Focus the Nico toggle on entry so there's an immediate, visible focus
    // target — without this the chat view opened with nothing focused at
    // all, leaving the remote's first press to go nowhere.
    LaunchedEffect(Unit) { runCatching { nicoFocusRequester.requestFocus() } }

    // Surface, not a plain .background() modifier — this is what actually
    // sets LocalContentColor to a color that reads against this background
    // (contentColorFor(background), i.e. the channel theme's light
    // onBackground). A raw background() modifier only paints a color, it
    // doesn't touch LocalContentColor, which otherwise stays at Compose's
    // default of plain black — the cause of the chat text and the Nico
    // square both rendering dark-on-dark here.
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
    Column(
        Modifier
            .fillMaxSize()
            // Up is one stop at a time, not a straight exit from anywhere in
            // here: from the chat bar it goes to Nico, and only a *second*
            // Up — now with Nico actually focused — leaves to the video.
            // This has to live up here rather than on the input field itself
            // (see ChatPanel's inputFieldModifier) because preview key events
            // reach this Column before they reach whatever's focused below
            // it, so this is the first and only place that sees every Up
            // press regardless of which of the two stops currently has focus.
            //
            // Both KeyDown and KeyUp phases have to be swallowed here, not
            // just KeyUp (where the actual action below fires) — this Column
            // is not an ancestor of the message list, so ChatPanel's own
            // Up/Down swallow on it never runs when focus is sitting in the
            // chat input field a sibling below. Left unconsumed, the KeyDown
            // phase fell through to Compose's default arrow-key focus
            // search, which happily found the nearest focusable thing
            // upward — a message's username, focusable via its own
            // clickable — and jumped focus (and the list's scroll) there,
            // at the same time this handler was also moving focus to Nico
            // on the KeyUp that followed. That's what "chat should not be
            // scrollable" was actually seeing: not a real scroll gesture,
            // just a focus-search side effect nothing here was blocking.
            .onPreviewKeyEvent { event ->
                if (event.key != Key.DirectionUp) {
                    false
                } else {
                    if (event.type == KeyEventType.KeyUp) {
                        // The top row (Nico, or CC or the vote beside it)
                        // leaves; from the chat bar, Up goes to Nico first.
                        if (nicoFocused || ccFocused || voteFocused) onExit() else runCatching { nicoFocusRequester.requestFocus() }
                    }
                    true
                }
            }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                channel,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            if (voteskip != null) {
                TvVoteskipButton(
                    vote = voteskip,
                    onVote = onVoteSkip,
                    focusRequester = voteFocusRequester,
                    onFocus = {
                        if (it) {
                            voteFocused = true
                            ccFocused = false
                        }
                    },
                    onRight = { runCatching { (if (ccAvailable) ccFocusRequester else nicoFocusRequester).requestFocus() } },
                    onDown = { runCatching { chatInputFocusRequester.requestFocus() } }
                )
            }
            if (ccAvailable) {
                TvSubtitleButton(
                    options = subtitles,
                    onSelect = onSelectSubtitle,
                    focusRequester = ccFocusRequester,
                    onFocused = {
                        ccFocused = it
                        voteFocused = false
                    },
                    onLeft = { if (voteskip != null) runCatching { voteFocusRequester.requestFocus() } },
                    onRight = { runCatching { nicoFocusRequester.requestFocus() } },
                    onDown = { runCatching { chatInputFocusRequester.requestFocus() } }
                )
            }
            // Explicit, not LocalContentColor — this square being legible in
            // both its on/off states is the whole point of it, so it doesn't
            // depend on ambient content color resolving correctly.
            val squareColor = MaterialTheme.colorScheme.onBackground
            Box(
                Modifier
                    .focusRequester(nicoFocusRequester)
                    .onFocusChanged {
                        nicoFocused = it.isFocused
                        if (it.isFocused) {
                            ccFocused = false
                            voteFocused = false
                        }
                    }
                    .focusable()
                    // Left to CC when it's there, or the vote; Right has
                    // nowhere to go. Both phases taken, so the default focus
                    // search (which runs on KeyDown) never picks something
                    // else.
                    .onPreviewKeyEvent { event ->
                        when (event.key) {
                            Key.DirectionLeft -> {
                                if (event.type == KeyEventType.KeyUp && (ccAvailable || voteskip != null)) {
                                    runCatching { (if (ccAvailable) ccFocusRequester else voteFocusRequester).requestFocus() }
                                }
                                true
                            }
                            Key.DirectionRight -> true
                            else -> false
                        }
                    }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyUp) {
                            false
                        } else if (event.key == Key.Enter || event.key == Key.DirectionCenter || event.key == Key.NumPadEnter) {
                            onToggleChatOverlay()
                            true
                        } else if (event.key == Key.DirectionDown) {
                            // Straight to the chat bar, deliberately not a
                            // default focus search — the message list sits
                            // in between in the layout and must never be
                            // what a Down press from here lands on.
                            runCatching { chatInputFocusRequester.requestFocus() }
                            true
                        } else {
                            false
                        }
                    }
                    .border(
                        2.dp,
                        if (nicoFocused) MaterialTheme.colorScheme.primary else Color.Transparent
                    )
                    .padding(6.dp)
                    .semantics {
                        contentDescription = if (chatOverlayOn) {
                            "Turn off Niconico chat overlay"
                        } else {
                            "Turn on Niconico chat overlay"
                        }
                    }
            ) {
                Box(
                    Modifier
                        .size(20.dp)
                        .then(
                            if (chatOverlayOn) {
                                Modifier.background(squareColor)
                            } else {
                                Modifier.border(2.dp, squareColor)
                            }
                        )
                )
            }
            }
        }

        // Same ChatPanel the phone layout uses (message list, input, send)
        // — no Polls/User List/Playlist content in it at all, so there's
        // nothing else TV-specific to hide here and no separate
        // implementation to keep in sync with the phone one.
        ChatPanel(
            messages = messages,
            canSend = connection == ConnectionState.CONNECTED,
            disabledHint = chatUnavailableHint(connection),
            showEmotes = showEmotes,
            emotes = emotes,
            onSend = onSendChat,
            highlightName = localUser,
            chatFilter = chatFilter,
            nameFlairs = nameFlairs,
            nameColors = nameColors,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            // No D-pad interaction with individual messages on TV — the
            // list stays pinned to the latest message and is never a focus
            // stop, so it can't get in the way of Nico <-> chat bar <-> video.
            messagesFocusable = false,
            inputFieldModifier = Modifier
                .focusRequester(chatInputFocusRequester)
                .onFocusChanged {
                    if (it.isFocused) {
                        ccFocused = false
                        voteFocused = false
                    }
                },
            // No touch to pick an emote with on TV, and the picker's grid
            // is its own separate focus surface this screen isn't built to
            // host — see ChatPanel's doc comment on the parameter.
            showEmotePickerButton = false,
            groupMessages = true,
            coolingDown = chatCoolingDown,
            box = chatBox
            // Spoiler reveal is handled inside ChatRow itself, keyed off
            // messagesFocusable (false here) — see its own comment. No
            // separate flag needed at this level.
        )
    }
    }
}

/**
 * TV's CC button, in TvChatView's top row left of Nico (and at the start
 * of hybrid chat's message box), drawn and focused the same way as Nico (a
 * primary-coloured outline when focused). OK turns the one track on or off,
 * or with several opens the same menu as the phone (SubtitleMenu), with
 * what's showing focused; picking from it or Back closes it and puts focus
 * back here, where it started.
 *
 * Right goes to Nico (in hybrid chat, the box) and Down to the chat bar
 * ([onRight], [onDown]); Left to the vote to skip, when it's there ([onLeft]);
 * Up is the screen's own (back to the video). Moves happen on KeyUp and both
 * phases are taken, so
 * Compose's own focus search (on KeyDown) never lands on anything else, as
 * with Nico.
 */
@Composable
private fun TvSubtitleButton(
    options: SubtitleOptions,
    onSelect: (Int?, String) -> Unit,
    focusRequester: FocusRequester,
    onFocused: (Boolean) -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onDown: () -> Unit,
    /** Its menu opening and closing (hybrid chat keeps its box up while the
     *  remote's in it, as focus goes into the menu). */
    onMenuOpen: (Boolean) -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    // The Left being let go was pressed here too. One pressed in hybrid chat's
    // box, which moves on as it goes down, comes up here: it only came as far
    // as this, and doesn't go on to the vote as well.
    var leftPressed by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var menuOptions by remember { mutableStateOf(options) }
    // As on the phone: the menu closes when the item changes under it.
    LaunchedEffect(options.key) { if (options.key != menuOptions.key) menuOpen = false }
    // Focus back here when the menu closes, whichever way: a pick, Back,
    // or the item changing.
    var menuWasOpen by remember { mutableStateOf(false) }
    LaunchedEffect(menuOpen) {
        onMenuOpen(menuOpen)
        if (menuOpen) menuWasOpen = true
        else if (menuWasOpen) {
            menuWasOpen = false
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
        }
    }
    Box {
        Box(
            Modifier
                .focusRequester(focusRequester)
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) {
                        leftPressed = false
                        onFocused(true)
                    }
                }
                .focusable()
                .onPreviewKeyEvent { event ->
                    val up = event.type == KeyEventType.KeyUp
                    when (event.key) {
                        Key.DirectionRight -> { if (up) onRight(); true }
                        Key.DirectionDown -> { if (up) onDown(); true }
                        Key.DirectionLeft -> {
                            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) leftPressed = true
                            else if (up && leftPressed) {
                                leftPressed = false
                                onLeft()
                            }
                            true
                        }
                        Key.Enter, Key.DirectionCenter, Key.NumPadEnter -> {
                            if (up) when {
                                options.names.size > 1 -> { menuOptions = options; menuOpen = true }
                                options.showing -> onSelect(null, options.key)
                                else -> onSelect(0, options.key)
                            }
                            true
                        }
                        else -> false
                    }
                }
                .border(2.dp, if (focused) MaterialTheme.colorScheme.primary else Color.Transparent)
                .padding(4.dp)
                .semantics {
                    contentDescription = when {
                        options.names.size > 1 -> "Subtitles"
                        options.showing -> "Turn off subtitles"
                        else -> "Turn on subtitles"
                    }
                }
        ) {
            Icon(
                if (options.showing) Icons.Default.ClosedCaption else Icons.Outlined.ClosedCaption,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(24.dp)
            )
        }
        SubtitleMenu(
            expanded = menuOpen,
            options = menuOptions,
            onDismiss = { menuOpen = false },
            onSelect = onSelect,
            focusCurrent = true
        )
    }
}

/**
 * TV's playlist view — the personal/unsynced-browsing counterpart to
 * TvChatView just above, reached the same way (D-pad Down from fullscreen
 * video) but ONLY while state.syncEnabled is false (see the isTv branch's
 * Down handler). Chat has no D-pad path at all in that mode: turning sync
 * off is a deliberate "I'm browsing on my own" choice, and a synced
 * channel-wide chat conversation sitting one Down press away from a personal
 * pick would be a strange mix, not a missing feature — so this view replaces
 * TvChatView entirely rather than sitting alongside it.
 *
 * Made to be driven with a remote and nothing else:
 *  - It opens on the item playing (or the first one that can be picked),
 *    focused once the list has actually drawn that row. Focusing it any
 *    sooner failed now and then, and left the remote's next press to land
 *    on the search box.
 *  - Up and Down go from row to row; Up from the top row reaches the search
 *    box, and Up from there (or Back from anywhere) goes back to the video.
 *  - OK on an item plays it and goes back to the video.
 *  - The search box is a button: the keyboard only comes up on OK, never
 *    just because focus passed over it (a TV keyboard takes the remote's
 *    keys for itself). Its search key, Down, or Back put it away again.
 *
 * MediaTypes.canResolveIndependently decides which rows can be picked, the
 * same rule PlaylistPanel greys rows out with, for the same reason (see that
 * function's own doc comment); the others can't take focus.
 */
@Composable
private fun TvPlaylistView(
    personalPickUid: Int,
    playlist: PersistentList<PlaylistItem>,
    onPersonalPick: (PlaylistItem) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val searchButtonFocus = remember { FocusRequester() }
    val searchFieldFocus = remember { FocusRequester() }
    // On the row focus is to go to: the one the view opens on, then the
    // first match after a search.
    val rowFocus = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var focusRow by remember { mutableIntStateOf(-1) }
    var searchFocused by remember { mutableStateOf(false) }

    val filtered = remember(playlist, query) {
        if (query.isBlank()) playlist
        else playlist.filter { it.title.contains(query, ignoreCase = true) }
    }

    // Brings [index] into view and focuses it once it's drawn (the list
    // only draws the rows on screen, a frame or two after scrolling), or
    // the search button when there's no row to go to.
    suspend fun focusOn(index: Int) {
        if (index < 0) {
            repeat(TV_FOCUS_TRIES) {
                withFrameNanos { }
                if (runCatching { searchButtonFocus.requestFocus(FocusDirection.Enter) }.getOrDefault(false)) return
            }
            return
        }
        focusRow = index
        runCatching { listState.scrollToItem(index) }
        repeat(TV_FOCUS_TRIES) {
            withFrameNanos { }
            if (runCatching { rowFocus.requestFocus(FocusDirection.Enter) }.getOrDefault(false)) return
        }
    }

    LaunchedEffect(Unit) { focusOn(TvPlaylistFocus.openingRow(playlist, personalPickUid)) }

    // Puts the keyboard away, and goes to the first match ([toResults]) or
    // back to the search button.
    fun finishSearch(toResults: Boolean) {
        keyboardController?.hide()
        editing = false
        val target = if (toResults) filtered.indexOfFirst(TvPlaylistFocus::pickable) else -1
        scope.launch { focusOn(target) }
    }
    // Back while searching puts the search away rather than leaving the view.
    BackHandler(enabled = editing) { finishSearch(toResults = false) }
    LaunchedEffect(editing) {
        if (!editing) return@LaunchedEffect
        withFrameNanos { }
        runCatching { searchFieldFocus.requestFocus() }
        keyboardController?.show()
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
    Column(Modifier.fillMaxSize()) {
        Text(
            "Playlist — browsing unsynced",
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
        )
        Text(
            "OK plays it  ·  Back returns to the video",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 10.dp)
        )

        if (editing) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search playlist") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .focusRequester(searchFieldFocus)
                    // Seen before the field itself, which would otherwise
                    // take Down to move its cursor: Down puts the keyboard
                    // away and goes to the results.
                    .onPreviewKeyEvent { event ->
                        if (event.key != Key.DirectionDown) {
                            false
                        } else {
                            if (event.type == KeyEventType.KeyDown) finishSearch(toResults = true)
                            true
                        }
                    },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { finishSearch(toResults = true) })
            )
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .focusRequester(searchButtonFocus)
                    .onFocusChanged { searchFocused = it.isFocused }
                    // The top of the view: Up from here goes back to the video.
                    // On a press made here, not on the release of the press
                    // that moved focus up here from the first row (that left
                    // at once), nor on a held Up still repeating.
                    .onPreviewKeyEvent { event ->
                        if (event.key != Key.DirectionUp) {
                            false
                        } else {
                            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) onExit()
                            true
                        }
                    }
                    .border(
                        if (searchFocused) 2.dp else 1.dp,
                        if (searchFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(4.dp)
                    )
                    .clickable { editing = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(
                    query.ifBlank { "Search playlist" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (query.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (playlist.isEmpty()) "The playlist is empty."
                    else "No matches for \"$query\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                // Same stable-key fix as PlaylistPanel in Panels.kt — see that
                // file's comment. On TV this one matters even more: rowFocused
                // is per-row remembered state, and an idx-suffixed key reset it
                // (losing the focus highlight) on every playlist mutation.
                itemsIndexed(filtered, key = { idx, item -> if (item.uid >= 0) "item_${item.uid}" else "pos_${idx}_${item.mediaId}" }) { idx, item ->
                    val personallyResolvable = TvPlaylistFocus.pickable(item)
                    val isPick = item.uid == personalPickUid
                    var rowFocused by remember { mutableStateOf(false) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            // Only on the row focus is being sent to (see
                            // focusOn); every other row is reached by plain
                            // D-pad moves.
                            .then(if (idx == focusRow) Modifier.focusRequester(rowFocus) else Modifier)
                            .background(
                                if (isPick) MaterialTheme.colorScheme.surfaceContainerHigh
                                else Color.Transparent
                            )
                            .alpha(if (personallyResolvable) 1f else 0.4f)
                            // Placed ahead of .clickable() below rather than
                            // a separate .focusable() — clickable already
                            // creates its own focus target for D-pad/keyboard
                            // input, and a second explicit .focusable() here
                            // would just add a redundant focus stop for the
                            // same row. onFocusChanged upstream of it still
                            // observes that same focus node's state.
                            .onFocusChanged { rowFocused = it.isFocused }
                            .border(
                                2.dp,
                                if (rowFocused) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                            // Plays it, and back to the video to watch it.
                            .clickable(enabled = personallyResolvable) {
                                onPersonalPick(item)
                                onExit()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isPick) {
                            Icon(
                                Icons.Default.PlayArrow, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isPick) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                buildString {
                                    append(item.duration)
                                    append(" · ")
                                    append(MediaTypes.label(item.type))
                                    if (!personallyResolvable) append(" · unavailable unsynced")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

/** Frames TV's views wait for a row to be drawn before giving up on
 *  focusing it (see TvPlaylistView's focusOn): a second, at the least. */
private const val TV_FOCUS_TRIES = 60

/** How often TV's playback bar (sync off) asks the player where it is while
 *  the bar is up, and while it isn't. */
private const val TV_TRANSPORT_REFRESH_MS = 250L
private const val TV_TRANSPORT_IDLE_REFRESH_MS = 1_000L

/**
 * TV's playback bar with sync off (see TvTransport): playing or paused,
 * where the video is along its length, and which keys do what. Never
 * focused: the keys belong to the video screen.
 */
@Composable
private fun TvTransportBar(
    positionSeconds: Double,
    lengthSeconds: Int,
    paused: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
            .padding(start = 48.dp, end = 48.dp, top = 40.dp, bottom = 28.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                contentDescription = if (paused) "Paused" else "Playing",
                tint = Color.White,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.width(16.dp))
            Text(TvTransport.clock(positionSeconds), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(16.dp))
            if (lengthSeconds > 0) {
                LinearProgressIndicator(
                    progress = { (positionSeconds / lengthSeconds).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.3f)
                )
                Spacer(Modifier.width(16.dp))
                Text(TvTransport.clock(lengthSeconds.toDouble()), color = Color.White, style = MaterialTheme.typography.titleMedium)
            } else {
                Text("Live", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (lengthSeconds > 0) "OK  play / pause        ◀ ▶  10 seconds        ▼  playlist"
            else "OK  play / pause        ▼  playlist",
            color = Color.White.copy(alpha = 0.75f),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun FullscreenPlayer(
    inPip: Boolean,
    emotes: EmoteSet,
    media: MediaFrame?,
    /** Read only where the overlay shows it (see WithMessages). */
    messages: State<PersistentList<ChatMessage>>,
    nicoEmotesOnly: Boolean,
    nicoTextOnly: Boolean,
    nicoEmoteOpacity: Float,
    nicoSpeed: Float,
    player: MediaTypes.Player,
    showEmotes: Boolean,
    unreadPm: UnreadPm?,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onExit: () -> Unit,
    chatOverlayOn: Boolean,
    nekoState: NekoOverlayState,
    playerContent: @Composable () -> Unit,
    onOpenPm: () -> Unit = {},
    /** Hybrid chat's chat, or null with it off (see HybridChatLayer). */
    hybridChat: (@Composable (Modifier, focusPm: Boolean) -> Unit)? = null,
    /** A PM's pill tapped with hybrid chat on: reply to it here. */
    onReplyPmHere: () -> Unit = {},
    /** Hybrid chat is showing, so PMs are seen as they land. */
    onPmsSeen: () -> Unit = {},
    /** Hybrid chat's down the right side of the screen, rather than the
     *  left (the default; Settings.hybridChatRight). */
    hybridChatOnRight: Boolean = false,
    /** Our own name, for hybrid chat's Show chat: whether someone's
     *  mentioned us meanwhile. */
    localName: String? = null
) {
    // Hybrid chat put away ("Hide chat", or Back) for this fullscreen visit;
    // and the last message there was then, for the Show chat pill's count.
    // Each time fullscreen opens, chat's back up (this leaves composition
    // with fullscreen; PiP keeps it, being the same layout).
    var hybridHidden by remember { mutableStateOf(false) }
    var hiddenAfterSeq by remember { mutableLongStateOf(Long.MIN_VALUE) }
    // Chat brought back by tapping a PM's pill: straight into the box to
    // reply. Any other time it comes up, the keyboard stays down, even with a
    // PM still being written (or it would pop up over the video on its own).
    var focusPmOnShow by remember { mutableStateOf(false) }
    // Back from picture-in-picture, chat comes up keyboard down too.
    LaunchedEffect(inPip) { if (inPip) focusPmOnShow = false }
    val hybridOn = hybridChat != null
    val hybridShowing = hybridOn && !hybridHidden && !inPip
    // Hybrid chat at the start of the controls' row (the left, but in a
    // right-to-left language): the row goes the other way round, so its Hide
    // chat is still beside chat, and exit's in the far corner, clear of it.
    val chatAtStart = hybridOn && hybridChatOnRight != (LocalLayoutDirection.current == LayoutDirection.Ltr)
    val controlsShowing = controlsVisible && !inPip
    fun hideHybrid() {
        hiddenAfterSeq = messages.value.lastOrNull()?.seq ?: Long.MIN_VALUE
        hybridHidden = true
        focusPmOnShow = false
    }
    // When chat comes up (into fullscreen with it on, Show chat, back from
    // picture-in-picture), the controls come up with it for a moment, so its
    // Hide chat and message box are seen, then fade with them.
    val controlsShown by rememberUpdatedState(controlsVisible)
    LaunchedEffect(hybridShowing) {
        if (hybridShowing && !controlsShown) onToggleControls()
    }
    // Back puts chat away before it leaves fullscreen. ChatPanel's own (the
    // message box focused) comes later, so it goes first.
    BackHandler(enabled = hybridShowing) { hideHybrid() }
    LaunchedEffect(hybridShowing, unreadPm) {
        if (hybridShowing && unreadPm != null) onPmsSeen()
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(player, hybridShowing) {
                // Hybrid chat up: it takes the taps on the video itself, so
                // a tap on chat doesn't toggle these (see HybridChatLayer).
                if (hybridShowing) return@pointerInput
                if (player == MediaTypes.Player.EMBED) {
                    // EmbedSurface's WebView handles touch across its whole
                    // surface for its own scrolling/zoom/link taps, the same
                    // way PlayerView's controller owns part of its area — see
                    // the identical fix on the windowed fullscreen button's
                    // reveal-on-touch listener above. A default-pass
                    // detectTapGestures here never sees a tap the WebView
                    // already consumed first, which meant this exit-
                    // fullscreen control could fade out on an EMBED item and
                    // then never come back — nothing else would reveal it.
                    // Initial pass, left unconsumed, observes every touch
                    // without taking it away from the WebView underneath.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        onToggleControls()
                    }
                } else {
                    detectTapGestures { onToggleControls() }
                }
            }
    ) {
        playerContent()

        // Nico comments don't fly with hybrid chat on: it's the chat itself.
        if (chatOverlayOn && !inPip && !hybridOn) {
            // Fills the whole screen itself (danmaku-style comments fly the
            // full width, on lanes spanning the full height), so no
            // alignment/sizing to set here beyond the default. Independent
            // of controlsVisible on purpose: once turned on, the overlay is
            // meant to stay up while you watch, Neko/mpv-style — not blink
            // out the moment the exit button/title fade away on that same
            // idle timer. `chatOverlayOn`/`nekoState` are hoisted up to
            // ChannelScreen and shared with the windowed player's own call
            // site — this has no on/off control of its own; that lives
            // solely in the TopAppBar, above the video.
            WithMessages(messages) { msgs ->
                NekoChatOverlay(
                    messages = msgs,
                    showEmotes = showEmotes,
                    emotes = emotes,
                    state = nekoState,
                    emotesOnly = nicoEmotesOnly,
                    textOnly = nicoTextOnly,
                    emoteOpacity = nicoEmoteOpacity,
                    speed = nicoSpeed
                )
            }
        }

        // The controls (below) dim the video while they're up. Under hybrid
        // chat, so the chat itself stays clear.
        AnimatedVisibility(visible = controlsShowing, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)))
        }

        if (hybridChat != null) {
            HybridChatLayer(
                visible = hybridShowing,
                // Into picture-in-picture it's just gone: no slide in a tiny
                // window.
                instant = inPip,
                onRight = hybridChatOnRight,
                // A tap on the video brings the controls up (or down), just
                // as it does without chat.
                onTapVideo = onToggleControls
            ) { chatModifier ->
                hybridChat(chatModifier, focusPmOnShow)
            }
        }

        AnimatedVisibility(visible = controlsShowing, enter = fadeIn(), exit = fadeOut()) {
            // Clear of a camera cutout at either end, as hybrid chat is; and,
            // with hybrid chat up, clear of it, on its side.
            Row(
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .then(if (hybridShowing) Modifier.clearOfHybridChat(atEnd = !chatAtStart) else Modifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Hybrid chat's Hide chat, or Show chat: at chat's end of the
                // row, beside the chat and never over it (in the corner, where
                // chat goes, while it's put away), up and gone with the rest.
                val chatToggle: @Composable (Modifier) -> Unit = { toggleModifier ->
                    HybridChatToggle(
                        showing = hybridShowing,
                        messages = messages,
                        since = hiddenAfterSeq,
                        localName = localName,
                        onClick = {
                            if (hybridShowing) {
                                hideHybrid()
                            } else {
                                hybridHidden = false
                            }
                        },
                        modifier = toggleModifier
                    )
                }
                if (hybridOn && chatAtStart) chatToggle(Modifier.padding(start = 12.dp))
                Row(
                    Modifier.weight(1f).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Same control, same corner, whichever way you got into
                    // fullscreen — tap it again to leave, the way YouTube's
                    // own player does. With hybrid chat at the start, the far
                    // corner from it.
                    val exitButton: @Composable () -> Unit = {
                        IconButton(onClick = onExit) {
                            Icon(Icons.Default.FullscreenExit, contentDescription = "Exit fullscreen", tint = Color.White)
                        }
                    }
                    if (!chatAtStart) exitButton()
                    Text(
                        media?.title.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Exit after it, at the row's end.
                        modifier = if (chatAtStart) Modifier.weight(1f) else Modifier
                    )
                    if (chatAtStart) exitButton()
                }
                if (hybridOn && !chatAtStart) chatToggle(Modifier.padding(end = 12.dp))
            }
        }

        // Stays up regardless of the auto-hiding controls: it's the only sign
        // of a new PM while chat is off screen. Not at all while hybrid chat's
        // showing, where the PM is right there in it; while it's put away,
        // under the controls' row, below its Show chat, on chat's side.
        if (!inPip && !hybridShowing) unreadPm?.let { unread ->
            Surface(
                onClick = {
                    if (hybridOn) {
                        focusPmOnShow = true
                        hybridHidden = false
                        onReplyPmHere()
                    } else {
                        onOpenPm()
                    }
                },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.align(if (chatAtStart) Alignment.TopStart else Alignment.TopEnd)
                    .padding(start = 12.dp, end = 12.dp, top = if (hybridOn) 72.dp else 12.dp)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (unread.count > 1) "PM from ${unread.from} (+${unread.count - 1})" else "PM from ${unread.from}",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * The system bars' real current size, read straight from the window each
 * time it lays out, for the windowed layout's top bar, content and bottom
 * bar.
 *
 * Compose's own WindowInsets.systemBars follows the bars' show/hide
 * animations and only takes the new size once an animation completes; when
 * one is cut short — leaving fullscreen rotates the phone back and shows the
 * bars at the same moment, and bar changes asked for around picture-in-
 * picture can be dropped — it can be left believing the bars are hidden.
 * That was the whole windowed layout slid up under the status bar and down
 * under the navigation buttons after PiP → fullscreen → windowed, until the
 * next keyboard or bar change. Reading the window's own current value
 * can't get stuck like that. (The keyboard still uses Compose's insets:
 * opening it always starts a fresh animation.)
 */
@Composable
private fun rememberSystemBarInsets(): WindowInsets {
    val view = LocalView.current
    var bars by remember { mutableStateOf(currentSystemBars(view)) }
    DisposableEffect(view) {
        val observer = view.viewTreeObserver
        val listener = android.view.ViewTreeObserver.OnGlobalLayoutListener {
            val now = currentSystemBars(view)
            if (now != bars) bars = now
        }
        observer.addOnGlobalLayoutListener(listener)
        bars = currentSystemBars(view)
        onDispose {
            if (observer.isAlive) observer.removeOnGlobalLayoutListener(listener)
            else view.viewTreeObserver.removeOnGlobalLayoutListener(listener)
        }
    }
    return remember(bars) { WindowInsets(bars.left, bars.top, bars.right, bars.bottom) }
}

private fun currentSystemBars(view: android.view.View): androidx.core.graphics.Insets =
    androidx.core.view.ViewCompat.getRootWindowInsets(view)
        ?.getInsets(WindowInsetsCompat.Type.systemBars())
        ?: androidx.core.graphics.Insets.NONE
