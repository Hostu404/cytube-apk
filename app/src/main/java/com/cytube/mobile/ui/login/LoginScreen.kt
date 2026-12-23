package com.cytube.mobile.ui.login

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cytube.mobile.data.AuthRepository
import com.cytube.mobile.data.SettingsStore
import com.cytube.mobile.data.guestNameToSave
import com.cytube.mobile.di.Graph
import com.cytube.mobile.net.GuestLogin
import com.cytube.mobile.ui.theme.CyTubePageTheme
import com.cytube.mobile.ui.theme.Ma
import com.cytube.mobile.ui.theme.MaTextField
import com.cytube.mobile.ui.theme.MaTopBar
import com.cytube.mobile.ui.theme.maFaint
import androidx.compose.foundation.background
import com.cytube.mobile.ui.theme.maPageColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LoginScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settingsStore = remember { SettingsStore(context) }
    val scope = rememberCoroutineScope()

    // The first Graph.auth() call opens the encrypted store (a Keystore
    // round trip, slow on low-end TV sticks) and savedSession() decrypts
    // it, so both run off the main thread; the screen shows a spinner
    // until they're done rather than a login form that may not apply.
    var auth by remember { mutableStateOf<AuthRepository?>(null) }
    var session by remember { mutableStateOf<AuthRepository.Session?>(null) }
    LaunchedEffect(Unit) {
        val (repo, saved) = withContext(Dispatchers.IO) {
            val repo = Graph.auth(context)
            repo to repo.savedSession()
        }
        session = saved
        auth = repo
    }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rememberMe by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var guestName by remember { mutableStateOf("") }
    // What's saved, as saved (see guestNameToSave); null until it's been
    // read. Only a real change is written: each write wakes everything
    // watching the settings, and this used to write the name back on every
    // visit, unchanged, twice.
    var savedGuestName by remember { mutableStateOf<String?>(null) }
    val guestPlaceholder = remember { "Guest" + (1000..9999).random() }
    LaunchedEffect(Unit) {
        val loaded = settingsStore.settings.first().guestName
        guestName = loaded
        savedGuestName = loaded
    }
    // Debounced save: write after typing settles rather than on every
    // keystroke.
    LaunchedEffect(guestName, savedGuestName) {
        val saved = savedGuestName ?: return@LaunchedEffect
        val wanted = guestNameToSave(guestName)
        if (wanted == saved) return@LaunchedEffect
        delay(500.milliseconds)
        if (settingsStore.setGuestName(guestName)) savedGuestName = wanted
    }
    // Leaving within the debounce cancels the save above; finish it on the
    // way out instead, on a scope that outlives this screen.
    val latestGuestName by rememberUpdatedState(guestName)
    val latestSavedGuestName by rememberUpdatedState(savedGuestName)
    DisposableEffect(Unit) {
        onDispose {
            val saved = latestSavedGuestName
            val name = latestGuestName
            if (saved != null && guestNameToSave(name) != saved) {
                Graph.appScope.launch { settingsStore.setGuestName(name) }
            }
        }
    }

    // The same quiet page as home (see Ma.kt): paper and ink on light, with
    // its grain; pure black on dark.
    CyTubePageTheme {
    Scaffold(
        modifier = Modifier.fillMaxSize().background(maPageColor()),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = { MaTopBar("Account", onBack) }
    ) { padding ->
        CompositionLocalProvider(LocalBringIntoViewSpec provides LoginScroll) {
        Column(
            // Scrolls, and stays clear of the keyboard. There's no room for
            // all of it with the phone on its side, where "Log in" and the
            // guest name were off the bottom with no way down to them, nor on
            // a TV, where the guest name was squashed flat.
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Ma.MarginStart, end = Ma.MarginEnd, top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val repo = auth
            val current = session
            if (repo == null) {
                Box(Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = maFaint(), strokeWidth = 1.5.dp)
                }
            } else if (current != null) {
                Text("Signed in as ${current.name}", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Your password is not kept on this device. Only the session cookie CyTube " +
                        "gave the app is kept, encrypted if you chose to stay signed in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    // logout() forgets the session at once and never blocks.
                    onClick = {
                        session = null
                        repo.logout()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Log out") }
            } else {
                val canLogIn = !busy && username.isNotBlank() && password.isNotBlank()
                fun logIn() {
                    busy = true; error = null
                    scope.launch {
                        when (val r = repo.login(username.trim(), password, rememberMe)) {
                            is AuthRepository.LoginOutcome.Success -> {
                                session = r.session
                                password = ""
                            }
                            is AuthRepository.LoginOutcome.Failure -> error = r.message
                            is AuthRepository.LoginOutcome.WebFlowUnavailable ->
                                error = "${r.reason}. You can still browse and chat as a guest."
                        }
                        busy = false
                    }
                }

                Text("Log in to CyTube", style = MaterialTheme.typography.titleLarge)

                MaTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = "Username",
                    enabled = !busy,
                    // A name, not a word: the keyboard leaves it as typed.
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                MaTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Password",
                    enabled = !busy,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { if (canLogIn) logIn() }),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                // The checkbox's touch area leaves 14dp around its box: pull
                // it left so the box sits on the page margin.
                Row(Modifier.offset(x = (-14).dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = rememberMe, onCheckedChange = { rememberMe = it }, enabled = !busy)
                    Text("Stay signed in")
                }

                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    enabled = canLogIn,
                    onClick = { logIn() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text("Log in")
                }

                Text(
                    "Without an account you join channels as a guest.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Space, not a divider line, before the guest section.
                Spacer(Modifier.height(32.dp))
                MaTextField(
                    value = guestName,
                    // Only what CyTube takes in a name: with anything else in
                    // it you'd join under a random one.
                    onValueChange = { guestName = it.filter(GuestLogin::isNameChar).take(GuestLogin.MAX_NAME) },
                    label = "Guest name",
                    placeholder = guestPlaceholder,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Shown in chat when you're not signed in. Letters, digits, - and _ " +
                        "only. Leave blank for a new random name every time you join a channel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }
    }
    }
}

/**
 * How far the page scrolls for what has focus: until it's in view, with a
 * fifth of the page to spare on either side where there's room, so the note
 * under the guest name comes with it (nothing there for a TV's remote to stop
 * at). Not Compose's own way on a TV, which is to put it 30% of the way down:
 * a text box asks for that both for itself and for the cursor in it, only one
 * can have it, and the page shakes by a pixel for as long as the box has focus.
 */
internal object LoginScroll : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val room = containerSize / 5
        // A few pixels over, too: with one exact place to be, a page that
        // moves by whole pixels can miss it, and never stops.
        val fits = size + 2 * room + 2 <= containerSize
        return if (fits) super.calculateScrollDistance(offset - room, size + 2 * room, containerSize)
            else super.calculateScrollDistance(offset, size, containerSize)
    }
}
