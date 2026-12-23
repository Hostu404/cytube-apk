package com.cytube.mobile.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cytube.mobile.BuildConfig
import com.cytube.mobile.R
import com.cytube.mobile.data.ChannelIndexRepository.PublicChannel
import com.cytube.mobile.data.UpdateAlerts
import com.cytube.mobile.data.isFavouriteChannel
import com.cytube.mobile.ui.channel.openInBrowser
import com.cytube.mobile.ui.isTvDevice
import com.cytube.mobile.ui.theme.CyTubePageTheme
import com.cytube.mobile.ui.theme.Ma
import com.cytube.mobile.ui.theme.MaSectionLabel
import com.cytube.mobile.ui.theme.MaTextField
import com.cytube.mobile.ui.theme.maFaint
import com.cytube.mobile.ui.theme.maIsLight
import androidx.compose.foundation.background
import com.cytube.mobile.ui.theme.maPageColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenChannel: (String) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenSettings: () -> Unit,
    /** Settings > Appearance > cot: Prince sits in the search bar (see Prince). */
    showPrince: Boolean = false,
    vm: HomeViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val isTv = remember { isTvDevice(context) }
    val focusManager = LocalFocusManager.current
    val initialFocusRequester = remember { FocusRequester() }
    val princeShown = showPrince && !isTv
    val prince = rememberPrinceState(SEARCH_HINT)
    // At Christmas, one time in four as this page opens, a frog in a Santa suit
    // walks across the search bar (see SantaWalk).
    val santa = rememberSantaVisit()
    // Update and news alerts (see UpdateAlerts), looked for at most twice a day
    // as this page opens, with nothing running in the background. TV shows a
    // new version only, and only as words by this one's name: nothing for the
    // remote to stop on, and nothing coming into the list under it.
    val updateAlerts = remember { UpdateAlerts(context.applicationContext) }
    val found by remember { updateAlerts.shown }.collectAsStateWithLifecycle(emptyList())
    val alerts = if (isTv) emptyList() else found
    val tvNewVersion = if (isTv) found.firstOrNull { it.update } else null
    LaunchedEffect(Unit) { updateAlerts.refreshInBackground() }
    val scope = rememberCoroutineScope()

    // Runs each time Home enters composition -- which, under
    // Navigation-Compose, is every time the homepage is navigated to:
    // leaving "home" for a channel/login/settings screen tears this
    // composable down, and coming back rebuilds it fresh. (Not when the app
    // returns from the background to Home; the list is refreshed next time
    // Home is navigated to, or with the Refresh button.) That makes this
    // the one place responsible for keeping the public channel list current -- see
    // HomeViewModel's own init{} doc comment for why refresh() was moved
    // here instead of living there. vm.refresh() (no force) still respects
    // ChannelIndexRepository's 60s cache, so bouncing in and out of a
    // channel doesn't hammer the scrape every time -- the manual Refresh
    // button (force = true) is what's left for "no, really, right now".
    LaunchedEffect(Unit) {
        if (isTv) {
            runCatching { initialFocusRequester.requestFocus() }
        } else {
            focusManager.clearFocus()
        }
        vm.refreshSession()
        vm.refresh()
    }

    // The quieter page palette and layout (see Ma.kt): white on light,
    // pure black on dark for OLED.
    CyTubePageTheme {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        modifier = Modifier.fillMaxSize().background(maPageColor()),
        // The page's own background (and grain) is drawn above, so the
        // Scaffold and top bar are see-through over it.
        containerColor = Color.Transparent,
        // Set explicitly: for a transparent container Scaffold can't work
        // out a text colour of its own.
        contentColor = colors.onBackground,
        topBar = {
            // A plain TopAppBar, not LargeTopAppBar — the large variant's
            // whole point is a tall, expanded title area meant to collapse
            // as the user scrolls, which just left a big empty gap above
            // "CyTube APK" here since nothing collapses it. This one sits
            // at the standard ~64dp height, so the title and everything
            // below it (search, favorites, the list) all sit higher.
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    // 16dp of the bar's own inset + 12 = the page's 28dp
                    // left margin.
                    // The version sits on the title's line (their baselines
                    // lined up).
                    Row(Modifier.padding(start = 12.dp)) {
                        Text("CyTube APK", fontWeight = FontWeight.SemiBold, modifier = Modifier.alignByBaseline())
                        Spacer(Modifier.width(8.dp))
                        when {
                            BuildConfig.VERSION_NAME.startsWith(BAN_HAMMER) -> BanHammerName(Modifier.alignByBaseline())
                            BuildConfig.VERSION_NAME.startsWith(SCULLY) -> ScullyName(Modifier.alignByBaseline())
                            else -> Text(
                                BuildConfig.VERSION_NAME,
                                style = MaterialTheme.typography.labelSmall,
                                color = maFaint(),
                                modifier = Modifier.alignByBaseline()
                            )
                        }
                        if (tvNewVersion != null) {
                            Text(
                                listOfNotNull(tvNewVersion.text, tvNewVersion.link?.removePrefix("https://")).joinToString("  ·  "),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 24.dp).alignByBaseline()
                            )
                        }
                    }
                },
                actions = {
                    TextButton(
                        onClick = onOpenLogin,
                        modifier = Modifier.focusRequester(initialFocusRequester)
                    ) {
                        Text(state.loggedInAs ?: "Log in", maxLines = 1)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = colors.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
            )
        },
        contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { padding ->
        // Looked up once a row, so kept as a set.
        val favouriteSet = remember(state.favourites) { state.favourites.toHashSet() }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // The navigation bar is see-through (MainActivity), so the list
            // can scroll under it, but ends clear of its buttons.
            contentPadding = PaddingValues(
                bottom = 32.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            )
        ) {
            // The banners and the search field are one item: a banner coming in
            // as an item of its own moved the field to another place in the
            // list, which made a new one, and the keyboard closed mid-search.
            item {
                alerts.forEach { alert ->
                    key(alert.id) {
                        AlertBanner(
                            alert,
                            onOpen = { alert.link?.let { openInBrowser(context, it) } },
                            onDismiss = { scope.launch { updateAlerts.dismiss(alert.id) } },
                            modifier = Modifier.fillMaxWidth().padding(start = Ma.MarginStart, end = Ma.MarginEnd, top = 8.dp)
                        )
                    }
                }
                SearchField(
                    query = state.query,
                    onQueryChange = vm::setQuery,
                    onSubmit = { state.submitName?.let(onOpenChannel) },
                    isTv = isTv,
                    santa = santa,
                    prince = prince.takeIf { princeShown }
                )
            }

            state.directEntryName?.let { name ->
                item {
                    DirectEntryCard(name = name, onClick = { onOpenChannel(name) })
                }
            }

            if (state.query.isBlank()) {
                if (state.favourites.isNotEmpty()) {
                    item { MaSectionLabel("Favorites") }
                    items(state.favourites, key = { "fav-$it" }) { name ->
                        SimpleChannelRow(
                            name = name,
                            isFavourite = true,
                            onClick = { onOpenChannel(name) },
                            onToggleFavourite = { vm.toggleFavourite(name) }
                        )
                    }
                }

                val recents = state.recents.filterNot { it in state.favourites }
                if (recents.isNotEmpty()) {
                    // The only section a user might want to reset: favorites
                    // are each removed individually, and the public list
                    // refreshes itself.
                    item {
                        MaSectionLabel("Recent") {
                            TextButton(
                                onClick = vm::clearRecents,
                                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)
                            ) {
                                Text("Clear".uppercase(), style = Ma.LabelStyle)
                            }
                        }
                    }
                    items(recents, key = { "rec-$it" }) { name ->
                        SimpleChannelRow(
                            name = name,
                            isFavourite = false,
                            onClick = { onOpenChannel(name) },
                            onToggleFavourite = { vm.toggleFavourite(name) }
                        )
                    }
                }
            }

            item {
                MaSectionLabel("Public channels") {
                    // Small and grey, spinner included: Prince (on cot) is
                    // the only thing on this page that should draw the eye
                    // by moving.
                    IconButton(onClick = { vm.refresh(force = true) }, enabled = !state.loading) {
                        if (state.loading) {
                            CircularProgressIndicator(
                                Modifier.size(16.dp),
                                color = maFaint(),
                                strokeWidth = 1.5.dp
                            )
                        } else {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Refresh",
                                tint = maFaint(),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (state.loading && state.filtered.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            Modifier.size(20.dp),
                            color = maFaint(),
                            strokeWidth = 1.5.dp
                        )
                    }
                }
            } else if (state.indexUnavailable && state.filtered.isEmpty()) {
                item { IndexUnavailableNote() }
            } else {
                items(state.filtered, key = { "pub-${it.name}" }) { channel ->
                    PublicChannelRow(
                        channel = channel,
                        // As the link spells it, capitals and all: see
                        // isFavouriteChannel.
                        isFavourite = isFavouriteChannel(channel.name, favouriteSet),
                        onClick = { onOpenChannel(channel.name) },
                        onToggleFavourite = { vm.toggleFavourite(channel.name) }
                    )
                }
                if (state.filtered.isEmpty() && state.query.isNotBlank()) {
                    item { EmptyResults(state.query) }
                }
            }
        }
    }
    }
}

/** Channel names in the lists. */
@Composable
private fun nameStyle() = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp)

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    isTv: Boolean,
    /** This visit's chance of Santa walking across the bar (see SantaWalk). */
    santa: SantaVisit,
    /** Set when cot is on: Prince, who sits in the bar. */
    prince: PrinceState? = null
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme
    // In the box: searching, which wakes Prince (see Prince).
    var searching by remember { mutableStateOf(false) }
    Box {
        MaTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = SEARCH_HINT,
            // The hint (with Prince, the one it takes letters from), and after it, at
            // midnight on New Year's Eve, fireworks (see NewYearFireworks): phone
            // only, and not while you're in the box.
            placeholderContent = { style ->
                Row(Modifier.height(IntrinsicSize.Min)) {
                    if (prince != null) PrinceHint(prince, SEARCH_HINT, style)
                    else Text(SEARCH_HINT, style = style, color = colors.onSurfaceVariant, maxLines = 1)
                    if (!isTv) {
                        NewYearFireworks(
                            shown = !searching,
                            modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp)
                        )
                    }
                }
            },
            // On TV the on-screen keyboard covers the screen and takes the
            // remote's D-pad itself, so after typing its action key is the way
            // out: it closes the keyboard and moves down to the results (the
            // "Join /name" card first, when the name is a valid channel). Before,
            // it tried to open the channel straight away, and when it couldn't
            // the keyboard just stayed up, leaving no way out but Back.
            keyboardOptions = KeyboardOptions(imeAction = if (isTv) ImeAction.Search else ImeAction.Go),
            keyboardActions = KeyboardActions(
                onGo = { onSubmit() },
                onSearch = {
                    keyboard?.hide()
                    focusManager.moveFocus(FocusDirection.Down)
                }
            ),
            leading = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailing = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = colors.onSurfaceVariant)
                    }
                }
                if (prince != null) {
                    Prince(
                        state = prince,
                        // Sitting on the bar's line: its feet at the bottom of
                        // its spot, just above the line. It's drawn about 32dp
                        // tall, reaching up out of its spot; the spot is room
                        // for it at the right and its pile of letters beside it.
                        modifier = Modifier
                            .align(Alignment.Bottom)
                            .padding(start = 8.dp, bottom = 2.dp)
                            .size(width = 64.dp, height = 38.dp),
                        wakeKey = query,
                        // Strolls only over an empty bar, and not while you're in it.
                        roam = query.isEmpty() && !searching,
                        // Searching wakes it, and it stays up while you are.
                        keepAwake = searching
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Ma.MarginStart, end = Ma.MarginEnd, top = 16.dp, bottom = 8.dp)
                .onFocusChanged { searching = it.isFocused }
                // A tap on Prince, wherever it's got to along the bar, is for it,
                // not for the box.
                .then(if (prince != null) Modifier.princeTaps(prince) else Modifier)
                .then(
                    if (isTv) {
                        // Focusing this field on TV pops the on-screen keyboard, and
                        // a bare D-pad Down press here was landing in the handoff
                        // between that IME window and the activity's own window —
                        // an "Input dispatching timed out (Application does not have
                        // a focused window)" ANR that reproduced every time on the
                        // TV emulator. onPreviewKeyEvent sees Down before the field
                        // (and the IME it triggers) ever gets a chance to touch it,
                        // so it's consumed here and turned into an explicit Compose
                        // focus move instead — no IME window transition involved.
                        // The keyboard is closed first, so focus doesn't move on
                        // with it still sitting over the list.
                        Modifier.onPreviewKeyEvent { event ->
                            if (event.key != Key.DirectionDown) {
                                false
                            } else {
                                if (event.type == KeyEventType.KeyDown) {
                                    keyboard?.hide()
                                    runCatching { focusManager.moveFocus(FocusDirection.Down) }
                                }
                                true
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        )
        // At Christmas, sometimes, a frog in a Santa suit walks across the bar (see
        // SantaWalk): phone only, setting off only while the bar's empty and not being
        // typed in, then seeing it through. Over its whole width, with the bar's own bottom
        // padding so that his ground is its line; taps go through him to the bar.
        if (!isTv) {
            SantaWalk(
                santa,
                barFree = query.isEmpty() && !searching,
                modifier = Modifier.matchParentSize().padding(bottom = 8.dp)
            )
        }
    }
}

/** "Join /name" for a typed channel name, as a raised card. Its colour is
 *  set here because the page's own surfaces are pure white or black. */
@Composable
private fun DirectEntryCard(name: String, onClick: () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (maIsLight()) Color(0xFFF7F2FA) else Color(0xFF1D1B20)
        ),
        modifier = Modifier.fillMaxWidth().padding(start = Ma.MarginStart - 8.dp, end = Ma.MarginEnd, top = 8.dp, bottom = 8.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text("Join /$name", style = nameStyle())
                Text(
                    "Open this channel directly, whether or not it is listed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PublicChannelRow(
    channel: PublicChannel,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(start = Ma.MarginStart, end = Ma.MarginEndBeforeButton, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                channel.pageTitle,
                style = nameStyle(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (channel.nowPlaying.isNotBlank()) {
                Text(
                    channel.nowPlaying,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // Just the number: it reads as a viewer count without an icon.
        Text(
            "${channel.userCount}",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp)
        )
        FavoriteButton(isFavourite, onToggleFavourite)
    }
}

@Composable
private fun SimpleChannelRow(
    name: String,
    isFavourite: Boolean,
    onClick: () -> Unit,
    onToggleFavourite: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(start = Ma.MarginStart, end = Ma.MarginEndBeforeButton, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("/$name", style = nameStyle(), modifier = Modifier.weight(1f))
        FavoriteButton(isFavourite, onToggleFavourite)
    }
}

/** Blue and filled for a favorite (blue marks what's yours), otherwise a
 *  quiet grey outline. */
@Composable
private fun FavoriteButton(isFavourite: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(
            if (isFavourite) Icons.Default.Star else Icons.Outlined.StarBorder,
            contentDescription = "Favorite",
            tint = if (isFavourite) MaterialTheme.colorScheme.primary else maFaint(),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun IndexUnavailableNote() {
    Column(Modifier.fillMaxWidth().padding(start = Ma.MarginStart, end = Ma.MarginEnd, top = 16.dp, bottom = 16.dp)) {
        Text("Channel list unavailable", style = nameStyle())
        Spacer(Modifier.height(8.dp))
        Text(
            "CyTube has no API for the public list, so it is read from the homepage. " +
                "You can still open any channel by typing its name above.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyResults(query: String) {
    Column(Modifier.fillMaxWidth().padding(start = Ma.MarginStart, end = Ma.MarginEnd, top = 16.dp, bottom = 16.dp)) {
        Text("No listed channel matches \"$query\"", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Unlisted channels do not appear here — enter the exact name to join one.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * The version's picture, standing in for its name, scully: her portrait in a circle. The picture
 * is graded warm and glowing (that's in the picture itself, res/drawable-nodpi/scully.webp). It
 * stays still and takes no taps. It stands where the name would, its middle on the middle of the
 * title's letters, and is the name for screen readers. A nightly's date still follows in the
 * version's usual small grey. Smoothed down from its bigger picture (mipmaps), as the hat and Apu
 * were.
 */
@Composable
internal fun ScullyName(modifier: Modifier = Modifier, versionName: String = BuildConfig.VERSION_NAME) {
    val scully = ImageBitmap.imageResource(R.drawable.scully).withMipMaps()
    val title = MaterialTheme.typography.titleLarge.fontSize
    val name = versionName.take(SCULLY.length)
    val rest = versionName.drop(SCULLY.length).trimStart()
    Row(modifier) {
        Layout(
            modifier = Modifier
                .alignByBaseline()
                .padding(start = PORTRAIT_GAP)
                .semantics { contentDescription = name }
                .drawWithCache {
                    val photo = Rect(Offset.Zero, size)
                    val circle = Path().apply { addOval(photo) }
                    val dstSize = IntSize(photo.width.roundToInt(), photo.height.roundToInt())
                    onDrawBehind {
                        clipPath(circle) { drawImage(scully, dstSize = dstSize, filterQuality = FilterQuality.High) }
                    }
                }
        ) { _, _ ->
            val side = PORTRAIT_SIZE.roundToPx()
            // Its baseline is the title's: that far below its middle, which puts its middle on
            // the middle of the title's letters.
            val baseline = (side / 2f + title.toPx() * TITLE_MIDDLE).roundToInt()
            layout(side, side, mapOf(FirstBaseline to baseline)) {}
        }
        if (rest.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                rest,
                style = MaterialTheme.typography.labelSmall,
                color = maFaint(),
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

/** This version's name. */
private const val SCULLY = "scully"

/**
 * The version's picture, standing in for its name, b&: the ban hammer, for the version that
 * brought moderator tools (res/drawable-nodpi/ban_hammer.webp, cropped from its drawing, its
 * edge cleaned of the white it was drawn on so no rim shows on a dark bar, and shrunk). Drawn
 * whole, a little taller than the title's letters, its middle on theirs, and the name for
 * screen readers. A nightly's date still follows in the version's usual small grey. Smoothed
 * down from its bigger picture (mipmaps), as Scully's portrait was.
 */
@Composable
internal fun BanHammerName(modifier: Modifier = Modifier, versionName: String = BuildConfig.VERSION_NAME) {
    val hammer = ImageBitmap.imageResource(R.drawable.ban_hammer).withMipMaps()
    val title = MaterialTheme.typography.titleLarge.fontSize
    val rest = versionName.removePrefix(BAN_HAMMER).trimStart()
    Row(modifier) {
        Layout(
            modifier = Modifier
                .alignByBaseline()
                .padding(start = PORTRAIT_GAP)
                .semantics { contentDescription = BAN_HAMMER }
                .drawWithCache {
                    val dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                    onDrawBehind { drawImage(hammer, dstSize = dstSize, filterQuality = FilterQuality.High) }
                }
        ) { _, _ ->
            val height = HAMMER_HEIGHT.roundToPx()
            val width = (height * hammer.width.toFloat() / hammer.height).roundToInt()
            // As Scully's portrait: its middle on the middle of the title's letters.
            val baseline = (height / 2f + title.toPx() * TITLE_MIDDLE).roundToInt()
            layout(width, height, mapOf(FirstBaseline to baseline)) {}
        }
        if (rest.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                rest,
                style = MaterialTheme.typography.labelSmall,
                color = maFaint(),
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

/** This version's name. */
private const val BAN_HAMMER = "b&"

/** The hammer's height, fixed in dp as the bar it sits in is. */
private val HAMMER_HEIGHT = 32.dp

/** The portrait: its size, and its room from the title. Fixed in dp, as the bar it sits in is. */
private val PORTRAIT_SIZE = 33.dp
private val PORTRAIT_GAP = 2.dp

/** How far the middle of the title's letters is above its baseline, as a share of its font size
 *  (Roboto's capitals are 0.71 of it tall; its small letters a little less). */
private const val TITLE_MIDDLE = 0.34f

/** The search bar's hint (which, with cot on, Prince takes letters from). */
private const val SEARCH_HINT = "Search channels…"

/** This picture, set up once to be smoothed down from its full size when it's drawn small
 *  (mipmaps) rather than left jagged. */
@Composable
private fun ImageBitmap.withMipMaps(): ImageBitmap = remember(this) { apply { asAndroidBitmap().setHasMipMap(true) } }
