package com.sarim.trinity

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sarim.trinity.data.CallEntry
import com.sarim.trinity.data.Conversation
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.SmsLinks
import com.sarim.trinity.ui.BackAction
import com.sarim.trinity.ui.LocalMotionEnabled
import com.sarim.trinity.ui.Motion
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.backAction
import com.sarim.trinity.ui.components.Hairline
import com.sarim.trinity.ui.components.MonoLabel
import com.sarim.trinity.ui.components.glassBlock
import com.sarim.trinity.ui.screens.BlockingScreen
import com.sarim.trinity.ui.screens.CallDetailScreen
import com.sarim.trinity.ui.screens.CallsScreen
import com.sarim.trinity.ui.screens.ContactsScreen
import com.sarim.trinity.ui.screens.HeldScreen
import com.sarim.trinity.ui.screens.MessagesScreen
import com.sarim.trinity.ui.screens.NewContactScreen
import com.sarim.trinity.ui.screens.NewMessageScreen
import com.sarim.trinity.ui.screens.PersonScreen
import com.sarim.trinity.ui.screens.SearchScreen
import com.sarim.trinity.ui.screens.SettingsScreen
import com.sarim.trinity.ui.v3.V3ShieldScreen
import com.sarim.trinity.ui.screens.ThreadScreen
import com.sarim.trinity.sms.MessageNotifier
import com.sarim.trinity.ui.components.UpdateOverlay
import com.sarim.trinity.ui.theme.Palette
import com.sarim.trinity.ui.theme.ThemePrefs
import com.sarim.trinity.ui.theme.TrinityTheme
import com.sarim.trinity.ui.v3.V3BottomBar
import com.sarim.trinity.ui.v3.V3DialerScreen
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** A tel: hand-off from another app, waiting to be shown on the dial pad. */
    private val dialRequests = MutableStateFlow<String?>(null)

    /** The tab a home-screen widget row asked for. */
    private val widgetTab = MutableStateFlow<Int?>(null)

    /** An sms:/mms: hand-off from another app, waiting to open a thread or composer. */
    private val messageRequests = MutableStateFlow<String?>(null)

    /** A notification tapped: which conversation to open. */
    private val threadRequests = MutableStateFlow<Pair<Long, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the system bars so IME insets are the single source of truth
        // for keyboard height on every supported Android version.
        enableEdgeToEdge()
        MessageNotifier.ensureChannels(this)
        ThemePrefs.load(this)
        uptake(intent)
        setContent {
            TrinityTheme {
                TrinityApp(dialRequests, messageRequests, threadRequests, widgetTab, onExit = { finish() })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        uptake(intent)
    }

    private fun uptake(intent: Intent?) {
        if (intent == null) return
        intent.getIntExtra(com.sarim.trinity.widget.TrinityWidgetProvider.EXTRA_TAB, -1)
            .takeIf { it in 0..3 }?.let { widgetTab.value = it }
        val threadId = intent.getLongExtra(MessageNotifier.EXTRA_THREAD, -1L)
        if (threadId >= 0) {
            threadRequests.value = threadId to intent.getStringExtra(MessageNotifier.EXTRA_ADDRESS).orEmpty()
            // A tapped conversation is a read conversation, whatever screen it opens on.
            intent.removeExtra(MessageNotifier.EXTRA_THREAD)
        }
        // A text link is not a dial request: resolve it before anything tel: related.
        val messageAddress = SmsLinks.address(intent.dataString)
        if (messageAddress != null) {
            messageRequests.value = messageAddress
            return
        }
        val action = intent.action
        if (action != Intent.ACTION_DIAL && action != Intent.ACTION_VIEW && action != Intent.ACTION_CALL) return
        val uri = intent.data
        if (uri == null) {
            if (action == Intent.ACTION_DIAL) dialRequests.value = ""
            return
        }
        val digits = uri.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: return
        dialRequests.value = digits
    }
}

private sealed interface Route {
    data class Tab(val index: Int) : Route
    data class Thread(val conversation: Conversation, val highlightId: Long? = null) : Route
    data class Contact(val person: Person) : Route
    data class NewContact(val number: String = "", val editing: Person? = null) : Route
    data class NewMessage(val to: String = "", val body: String = "") : Route
    data object Blocking : Route
    data object Held : Route
    data object Dialpad : Route
    data object Settings : Route
    data object Search : Route
    data class CallDetail(val entry: CallEntry) : Route
}

@Composable
private fun TrinityApp(
    dialRequests: MutableStateFlow<String?>,
    messageRequests: MutableStateFlow<String?>,
    threadRequests: MutableStateFlow<Pair<Long, String>?>,
    widgetTab: MutableStateFlow<Int?>,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { TrinityState(context, scope) }
    val motionOn = state.motionEnabled

    var granted by remember { mutableStateOf(state.hasCorePermissions()) }
    var route by remember { mutableStateOf<Route>(Route.Tab(state.startTab)) }
    var lastBackPrompt by remember { mutableStateOf(0L) }

    // Back mirrors the way in: the stack is pushed on every step inward, so the
    // gesture undoes the last one (Held → Blocking → tab) instead of guessing.
    val backStack = remember { mutableStateListOf<Route>() }

    fun go(next: Route) {
        lastBackPrompt = 0L
        if (next is Route.Tab) {
            backStack.clear()
        } else if (next != route) {
            backStack.add(route)
        }
        route = next
    }

    fun parentOf(current: Route): Route = when (current) {
        is Route.CallDetail -> Route.Tab(1)
        Route.Dialpad -> Route.Tab(0)
        is Route.Contact, is Route.NewContact -> Route.Tab(2)
        is Route.Thread, is Route.NewMessage -> Route.Tab(3)
        Route.Settings, Route.Blocking, Route.Held -> Route.Tab(4)
        Route.Search -> Route.Tab(state.startTab)
        else -> Route.Tab(1)
    }

    fun goBack() {
        lastBackPrompt = 0L
        if (backStack.isNotEmpty()) {
            route = backStack.removeAt(backStack.lastIndex)
        } else {
            route = parentOf(route)
        }
    }

    LaunchedEffect(Unit) {
        widgetTab.collect { tab ->
            if (tab != null) {
                widgetTab.value = null
                // The widget's destinations predate the five-tab layout: 0 = Calls
                // history (now Recents), 1 = Messages, 2 = Contacts, 3 = Held.
                go(
                    when (tab) {
                        0 -> Route.Tab(1)
                        1 -> Route.Tab(3)
                        2 -> Route.Tab(2)
                        3 -> Route.Held
                        else -> Route.Tab(state.startTab)
                    },
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        dialRequests.collect { number ->
            if (number != null) {
                dialRequests.value = null
                if (number.isNotBlank()) state.typeDigits(number)
                go(Route.Tab(0))
            }
        }
    }

    LaunchedEffect(Unit) {
        messageRequests.collect { address ->
            if (!address.isNullOrBlank()) {
                messageRequests.value = null
                val conversation = state.conversationForNumber(address)
                go(
                    if (conversation != null) Route.Thread(conversation)
                    else Route.NewMessage(to = address),
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        threadRequests.collect { request ->
            if (request != null) {
                threadRequests.value = null
                state.refresh()
                go(Route.Thread(state.conversationFor(request.first, request.second)))
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        granted = state.hasCorePermissions()
    }

    LaunchedEffect(granted) {
        if (granted) state.refresh()
    }

    // Once per launch: show a release found earlier, and look again if it has been a while.
    LaunchedEffect(Unit) { state.startUpdateWatch() }

    // System back never leaves in one press. It first unwinds the navigation
    // stack, then returns to the chosen start tab, and on that tab it arms a
    // short-lived "press again" confirmation. Child screens with their own
    // BackHandler (selection mode, dialogs) still get the gesture first.
    BackHandler(enabled = true) {
        val now = SystemClock.elapsedRealtime()
        when (backAction((route as? Route.Tab)?.index, state.startTab, lastBackPrompt, now)) {
            BackAction.Nested -> goBack()
            BackAction.Home -> go(Route.Tab(state.startTab))
            BackAction.Prompt -> {
                lastBackPrompt = now
                Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
            }
            BackAction.Exit -> {
                lastBackPrompt = 0L
                onExit()
            }
        }
    }

    if (!granted) {
        PermissionGate(
            onGrant = { launcher.launch(state.requiredPermissions.toTypedArray()) },
        )
        return
    }

    CompositionLocalProvider(LocalMotionEnabled provides state.motionEnabled) {
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bone)
            .statusBarsPadding()
            .navigationBarsPadding()
            // Edge-to-edge windows no longer shrink themselves for the keyboard.
            // Consume the IME inset so a compose box and its Send row stay above it.
            .imePadding(),
    ) {
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = route,
                transitionSpec = {
                    val ms = Motion.SCREEN_MS
                    if (!motionOn) {
                        fadeIn(animationSpec = snap<Float>()) togetherWith
                            fadeOut(animationSpec = snap<Float>())
                    } else {
                        (fadeIn(animationSpec = tween<Float>(ms, easing = Motion.Easing)) +
                            slideInHorizontally(
                                animationSpec = tween<IntOffset>(ms, easing = Motion.Easing),
                                initialOffsetX = { it / 14 },
                            )) togetherWith
                            (fadeOut(animationSpec = tween<Float>(ms, easing = Motion.Easing)) +
                                slideOutVertically(
                                    animationSpec = tween<IntOffset>(ms, easing = Motion.Easing),
                                    targetOffsetY = { -it / 20 },
                                ))
                    }
                },
                label = "trinity-route",
            ) { current ->
                when (current) {
                is Route.Tab -> when (current.index) {
                    0 -> V3DialerScreen(
                        state = state,
                        onNewContact = { go(Route.NewContact(it)) },
                        onNewMessage = { go(Route.NewMessage(to = it)) },
                    )
                    1 -> CallsScreen(
                        state = state,
                        onOpenDialpad = { go(Route.Tab(0)) },
                        onOpenDetail = { go(Route.CallDetail(it)) },
                        onSearch = { go(Route.Search) },
                        onBlocking = { go(Route.Blocking) },
                        onSettings = { go(Route.Settings) },
                    )
                    2 -> ContactsScreen(
                        state = state,
                        onOpenPerson = { go(Route.Contact(it)) },
                        onSearch = { go(Route.Search) },
                        onNewContact = { go(Route.NewContact()) },
                        onSettings = { go(Route.Settings) },
                        onCall = { person -> state.call(person.number, person.name) },
                        onMessage = { person -> go(Route.NewMessage(to = person.number)) },
                    )
                    3 -> MessagesScreen(
                        state = state,
                        onOpenThread = { go(Route.Thread(it)) },
                        onSearch = { go(Route.Search) },
                        onNewMessage = { go(Route.NewMessage()) },
                        onNewContact = { go(Route.NewContact(it)) },
                        onBlocking = { go(Route.Blocking) },
                        onReview = { go(Route.Held) },
                        onSettings = { go(Route.Settings) },
                        onOpenScheduled = { entry ->
                            val existing = state.conversationForNumber(entry.address)
                            if (existing != null) go(Route.Thread(existing))
                            else go(Route.NewMessage(to = entry.address))
                        },
                    )
                    4 -> V3ShieldScreen(
                        state = state,
                        onSettings = { go(Route.Settings) },
                        onBlocking = { go(Route.Blocking) },
                        onHeld = { go(Route.Held) },
                    )
                    else -> V3ShieldScreen(
                        state = state,
                        onSettings = { go(Route.Settings) },
                        onBlocking = { go(Route.Blocking) },
                        onHeld = { go(Route.Held) },
                    )
                }

                is Route.Thread -> ThreadScreen(
                    state = state,
                    conversation = current.conversation,
                    highlightId = current.highlightId,
                    onBack = { go(Route.Tab(3)) },
                    onBlocking = { go(Route.Blocking) },
                    onNewContact = { go(Route.NewContact(it)) },
                    onForward = { body -> go(Route.NewMessage(body = body)) },
                )

                is Route.NewMessage -> NewMessageScreen(
                    state = state,
                    initialTo = current.to,
                    initialBody = current.body,
                    onBack = { go(Route.Tab(3)) },
                    onSent = { threadId, address ->
                        state.refresh()
                        go(Route.Thread(state.conversationFor(threadId ?: -1L, address)))
                    },
                )

                is Route.Contact -> PersonScreen(
                    state = state,
                    person = state.contacts.firstOrNull { it.id == current.person.id } ?: current.person,
                    onBack = { go(Route.Tab(2)) },
                    onEdit = { go(Route.NewContact(editing = it)) },
                    onMessage = { go(Route.NewMessage(to = it)) },
                    onOpenThread = { go(Route.Thread(it)) },
                    onOpenCall = { go(Route.CallDetail(it)) },
                    onOpenCalls = { go(Route.Tab(1)) },
                )

                is Route.CallDetail -> CallDetailScreen(
                    state = state,
                    entry = current.entry,
                    onBack = { go(Route.Tab(1)) },
                    onNewContact = { go(Route.NewContact(it)) },
                )

                Route.Blocking -> BlockingScreen(
                    state = state,
                    onBack = { go(Route.Tab(state.startTab)) },
                    onHeld = { go(Route.Held) },
                )

                Route.Held -> HeldScreen(state = state, onBack = { go(Route.Blocking) })

                Route.Dialpad -> V3DialerScreen(
                    state = state,
                    onNewContact = { go(Route.NewContact(it)) },
                    onNewMessage = { go(Route.NewMessage(to = it)) },
                )

                is Route.NewContact -> NewContactScreen(
                    state = state,
                    initialNumber = current.number,
                    editing = current.editing,
                    onBack = { go(Route.Tab(2)) },
                    onSaved = {
                        state.refresh()
                        go(Route.Tab(2))
                    },
                )

                Route.Settings -> SettingsScreen(
                    state = state,
                    onBack = { go(Route.Tab(4)) },
                    onBlocking = { go(Route.Blocking) },
                    onHeld = { go(Route.Held) },
                )

                Route.Search -> SearchScreen(
                    state = state,
                    onBack = { goBack() },
                    onOpenCall = { go(Route.CallDetail(it)) },
                    onOpenThread = { threadId, address, highlight ->
                        state.rememberSearch(state.searchQuery)
                        state.refresh()
                        go(Route.Thread(state.conversationFor(threadId, address), highlight))
                    },
                    onOpenContact = { go(Route.Contact(it)) },
                )
                }
            }
        }

        if (route is Route.Tab) {
            V3BottomBar(
                selected = (route as Route.Tab).index,
                unread = state.unreadTotal,
                onSelect = { go(Route.Tab(it)) },
            )
        }
    }

    // Over everything, so it cannot be missed or half-covered.
    state.availableUpdate?.takeIf { state.updateOverlay }?.let { release ->
        UpdateOverlay(
            release = release,
            onLater = { state.hideUpdate() },
            onSkip = { state.skipUpdate() },
        )
    }
    }
    }
}

@Composable
private fun TrinityTabBar(selected: Int, onSelect: (Int) -> Unit) {
    if (Palette.isMaterial) {
        // A floating bar rather than a docked one: rounded, a shade translucent, so
        // the page shows through its edges instead of ending in a hard seam.
        val scheme = MaterialTheme.colorScheme
        if (Palette.isExpressive) {
            // Modular: one glass block per tab, each carrying its own colour. No slab
            // and no gradient across the bar.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                listOf(
                    Triple("Calls", Icons.Outlined.Phone, 0),
                    Triple("Messages", Icons.Outlined.Message, 1),
                    Triple("Contacts", Icons.Outlined.Contacts, 2),
                ).forEach { (label, icon, index) ->
                    val active = selected == index
                    Column(
                        Modifier
                            .weight(1f)
                            .glassBlock(
                                Palette.Accents[index % Palette.Accents.size],
                                24.dp,
                                if (active) 1.25f else 0.55f,
                            )
                            .clickable { onSelect(index) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            label,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                            color = if (active) scheme.onSurface else scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            return
        }
        val shape = RoundedCornerShape(26.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(shape)
                .background(Palette.Glass),
        ) {
        NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
            listOf(
                Triple("Calls", Icons.Outlined.Phone, 0),
                Triple("Messages", Icons.Outlined.Message, 1),
                Triple("Contacts", Icons.Outlined.Contacts, 2),
            ).forEach { (label, icon, index) ->
                NavigationBarItem(
                    selected = selected == index,
                    onClick = { onSelect(index) },
                    icon = {
                        Icon(
                            icon,
                            contentDescription = label,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = if (Palette.isExpressive) {
                            scheme.primaryContainer
                        } else {
                            scheme.secondaryContainer
                        },
                        selectedIconColor = scheme.onSecondaryContainer,
                        selectedTextColor = scheme.onSurface,
                        unselectedIconColor = scheme.onSurfaceVariant,
                        unselectedTextColor = scheme.onSurfaceVariant,
                    ),
                )
            }
        }
        }
        return
    }

    Column {
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .height(74.dp)
                .background(Palette.Paper)
                .padding(top = 10.dp, bottom = 10.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TabItem("CALLS", Icons.Outlined.Phone, selected == 0, Modifier.weight(1f)) { onSelect(0) }
            TabItem("MESSAGES", Icons.Outlined.Message, selected == 1, Modifier.weight(1f)) { onSelect(1) }
            TabItem("CONTACTS", Icons.Outlined.Contacts, selected == 2, Modifier.weight(1f)) { onSelect(2) }
        }
    }
}

@Composable
private fun TabItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // The active tab sits on a pale green wash: the paper look has a little colour
    // in it now, but only ever behind ink.
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(if (active) Modifier.background(Palette.GreenWash) else Modifier)
            .clickable { onClick() },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (active) Palette.Ink else Palette.Faint,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.height(5.dp))
        MonoLabel(label, color = if (active) Palette.Ink else Palette.Faint, size = 8)
        if (active) {
            Spacer(Modifier.height(5.dp))
            Box(
                Modifier
                    .width(16.dp)
                    .height(2.dp)
                    .background(Palette.Green),
            )
        }
    }
}

@Composable
private fun PermissionGate(onGrant: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Bone)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(40.dp))
        MonoLabel("TRINITY", size = 9)
        Spacer(Modifier.height(6.dp))
        Text(
            "One app for calls,\nmessages and contacts",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = Palette.Ink,
            lineHeight = 38.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Your rules stay on this device.",
            fontSize = 13.sp,
            color = Palette.Muted,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(26.dp))
        listOf(
            "Contacts" to "to block by name",
            "SMS" to "to read and hold texts",
            "Call log" to "to show recent calls",
        ).forEach { (title, why) ->
            Row(Modifier.padding(vertical = 10.dp)) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Palette.Ink)
                Spacer(Modifier.width(8.dp))
                Text(why, fontSize = 12.sp, color = Palette.Muted, modifier = Modifier.weight(1f))
            }
            Hairline()
        }
        Spacer(Modifier.height(26.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(Palette.Ink, androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                .clickable { onGrant() },
            contentAlignment = Alignment.Center,
        ) {
            MonoLabel("ALLOW ACCESS", color = Palette.Paper, size = 10)
        }
    }
}
