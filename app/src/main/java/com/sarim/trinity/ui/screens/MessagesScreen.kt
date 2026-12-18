package com.sarim.trinity.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.Conversation
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.RuleHit
import com.sarim.trinity.data.ScheduledMessage
import com.sarim.trinity.data.T9
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.Avatar
import com.sarim.trinity.ui.components.BottomAction
import com.sarim.trinity.ui.components.EmptyNote
import com.sarim.trinity.ui.components.Hairline
import com.sarim.trinity.ui.components.glassBlock
import com.sarim.trinity.ui.components.InkSheet
import com.sarim.trinity.ui.components.MonoLabel
import com.sarim.trinity.ui.components.Selection
import com.sarim.trinity.ui.components.SelectionAction
import com.sarim.trinity.ui.components.SelectionBar
import com.sarim.trinity.ui.components.SelectionMark
import com.sarim.trinity.ui.components.SheetAction
import com.sarim.trinity.ui.components.uiLabel
import com.sarim.trinity.ui.formatNumber
import com.sarim.trinity.ui.relativeStamp
import com.sarim.trinity.ui.theme.Palette
import com.sarim.trinity.ui.v3.V3Avatar
import com.sarim.trinity.ui.v3.V3Chip
import com.sarim.trinity.ui.v3.V3Fab
import com.sarim.trinity.ui.v3.V3Header
import com.sarim.trinity.ui.v3.V3SearchField
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class MessageFilter { All, Unread, Scheduled }

@Composable
fun MessagesScreen(
    state: TrinityState,
    onOpenThread: (Conversation) -> Unit,
    onSearch: () -> Unit,
    onNewMessage: () -> Unit,
    onNewContact: (String) -> Unit,
    onBlocking: () -> Unit,
    onReview: () -> Unit,
    onSettings: () -> Unit,
    onOpenScheduled: (ScheduledMessage) -> Unit = {},
) {
    val rules by state.blockStore.rules.collectAsState()
    // Sorted into hidden and shown once per conversation list, not on every recomposition.
    val hiddenThreads = remember(state.conversations) {
        state.conversations.count { it.rule?.hidesSender == true }
    }
    val visible = remember(state.conversations) {
        state.conversations.filter { it.rule == null || !it.rule.hidesSender }
    }
    val hiddenCount = hiddenThreads + state.blockedMessages.size
    val quarantined = hiddenCount + state.held.size

    var menuFor by remember { mutableStateOf<Conversation?>(null) }
    var confirmDelete by remember { mutableStateOf<Conversation?>(null) }
    val clipboard = LocalClipboardManager.current

    // Long press picks rows; tapping then adds or drops them instead of opening.
    val selection = remember { Selection<Conversation> { it.threadId } }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(MessageFilter.All) }
    var query by remember { mutableStateOf("") }
    var showTools by remember { mutableStateOf(false) }

    val t9People = remember(query, state.contacts) {
        if (query.isBlank()) emptyList()
        else T9.filterContacts(query, state.contacts).map { it.first }
    }
    val filteredConversations = remember(visible, filter, query, t9People) {
        visible.filter { conversation ->
            val inFilter = when (filter) {
                MessageFilter.All, MessageFilter.Scheduled -> true
                MessageFilter.Unread -> conversation.unread > 0
            }
            val matches = query.isBlank() ||
                conversation.displayName.contains(query, ignoreCase = true) ||
                conversation.shownNumber.contains(query, ignoreCase = true) ||
                conversation.address.contains(query, ignoreCase = true) ||
                conversation.snippet.contains(query, ignoreCase = true) ||
                BlockMatcher.sameNumber(query, conversation.address) ||
                t9People.any { BlockMatcher.sameNumber(it.number, conversation.address) }
            inFilter && matches && filter != MessageFilter.Scheduled
        }
    }
    val scheduledList = remember(state.scheduledItems, filter, query, t9People) {
        state.scheduledItems.filter { entry ->
            val inFilter = filter != MessageFilter.Unread
            val contact = state.contacts.firstOrNull {
                BlockMatcher.sameNumber(it.number, entry.address)
            }
            val matches = query.isBlank() ||
                entry.body.contains(query, ignoreCase = true) ||
                entry.address.contains(query, ignoreCase = true) ||
                (contact?.name?.contains(query, ignoreCase = true) == true) ||
                BlockMatcher.sameNumber(query, entry.address) ||
                t9People.any { BlockMatcher.sameNumber(it.number, entry.address) }
            inFilter && matches && filter != MessageFilter.Unread
        }
    }
    val latestQuarantined = remember(state.held, state.blockedMessages) {
        val heldNewest = state.held.maxByOrNull { it.date }
        val inboxNewest = state.blockedMessages.maxByOrNull { it.date }
        listOfNotNull(
            heldNewest?.let { it.date to it.body },
            inboxNewest?.let { it.date to it.body },
        ).maxByOrNull { it.first }
    }

    val picked = if (selection.active) filteredConversations.filter { selection.contains(it) } else emptyList()

    LaunchedEffect(filter, query) {
        if (selection.active) selection.clear()
    }

    // The banner walks every route to the SMS role, and lands on the default-apps
    // page when the device's own role dialog closes itself on arrival.
    val askForSmsRole = com.sarim.trinity.ui.components.rememberRoleAsker(state) { _ -> }

    // Coming back to the tab always re-reads the provider: new texts, new counts.
    LaunchedEffect(Unit) {
        state.refreshIfStale()
        state.refreshScheduled()
    }

    // Back drops the selection before it leaves the tab.
    androidx.activity.compose.BackHandler(enabled = selection.active) { selection.clear() }

    Column(Modifier.fillMaxSize()) {
        MessagesHeader(
            query = query,
            onQuery = { query = it },
            filter = filter,
            onFilter = { filter = it },
            unreadCount = visible.count { it.unread > 0 },
            scheduledCount = state.scheduledItems.size,
            quarantinedCount = quarantined,
            onReview = onReview,
            onTools = { showTools = true },
        )

        if (!state.isDefaultSmsApp()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.Wash)
                    .clickable { askForSmsRole(TrinityState.DefaultApp.Sms) }
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Blocking can't stop delivery yet",
                    fontSize = 11.sp,
                    color = Palette.Ink,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                MonoLabel(uiLabel("MAKE DEFAULT"), color = Palette.Ink, size = 8)
            }
            Hairline()
        }

        // The list takes the room left over, so the primary action below it is
        // always at the bottom of the screen — even when there is nothing to list.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val showQuarantine = filter == MessageFilter.All &&
                query.isBlank() && quarantined > 0
            val hasAny = scheduledList.isNotEmpty() ||
                (filter != MessageFilter.Scheduled && filteredConversations.isNotEmpty()) ||
                showQuarantine
            when {
                state.smsProviderMissing -> EmptyNote(
                    "This device has no SMS store. Nothing to read here.",
                )

                !hasAny -> EmptyNote(
                    when {
                        query.isNotBlank() -> "No messages match \"$query\"."
                        filter == MessageFilter.Unread -> "No unread conversations."
                        filter == MessageFilter.Scheduled -> "No scheduled messages."
                        else -> "No conversations yet."
                    },
                )

                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    // Room for the bar while rows are picked, for the button otherwise.
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        bottom = if (selection.active) 128.dp else 96.dp,
                    ),
                ) {
                    items(
                        scheduledList,
                        key = { "scheduled-${it.id}" },
                        contentType = { "scheduled" },
                    ) { entry ->
                        val contact = state.contacts.firstOrNull {
                            BlockMatcher.sameNumber(it.number, entry.address)
                        }
                        ScheduledConversationRow(
                            entry = entry,
                            contact = contact,
                            simTag = if (state.simCards.size >= 2) {
                                state.simCards.firstOrNull {
                                    it.subscriptionId == entry.subscriptionId
                                }?.let { (it.slotIndex + 1).toString() }
                            } else {
                                null
                            },
                            onClick = { onOpenScheduled(entry) },
                        )
                        MessageDivider()
                    }
                    if (filter != MessageFilter.Scheduled) {
                        items(
                            filteredConversations,
                            key = { it.threadId },
                            contentType = { "conversation" },
                        ) { conversation ->
                            val contact = state.contacts.firstOrNull {
                                BlockMatcher.sameNumber(it.number, conversation.address)
                            }
                            SwipeableConversationRow(
                                conversation = conversation,
                                contact = contact,
                                simTag = if (state.simCards.size >= 2) {
                                    state.simCards.firstOrNull {
                                        it.subscriptionId == conversation.subscriptionId
                                    }?.let { (it.slotIndex + 1).toString() }
                                } else {
                                    null
                                },
                                selecting = selection.active,
                                selected = selection.contains(conversation),
                                onOpen = {
                                    if (selection.active) selection.toggle(conversation)
                                    else onOpenThread(conversation)
                                },
                                onLongPress = { selection.start(conversation) },
                                onSwipeDelete = { confirmDelete = conversation },
                            )
                            MessageDivider()
                        }
                    }
                    if (showQuarantine) {
                        item(key = "quarantine", contentType = "quarantine") {
                            QuarantineRow(
                                count = quarantined,
                                preview = latestQuarantined?.second,
                                date = latestQuarantined?.first ?: 0L,
                                onClick = onReview,
                            )
                        }
                    }
                }
            }

            // It floats over the list: rows keep scrolling under the glass, so
            // nothing sits on a solid strip of its own. While rows are picked the
            // bar above takes its place, with what can be done to them.
            if (selection.active) {
                SelectionBar(
                    count = picked.size,
                    actions = buildList {
                        if (picked.size == 1) {
                            add(SelectionAction("Actions") { menuFor = picked.first() })
                        }
                        add(
                            SelectionAction("Read") {
                                state.markThreadsRead(picked.map { it.threadId })
                                selection.clear()
                            },
                        )
                        val anyUnmuted = picked.any { !it.muted }
                        add(
                            SelectionAction(if (anyUnmuted) "Mute" else "Unmute") {
                                state.setThreadsMuted(picked.map { it.threadId }, anyUnmuted)
                                selection.clear()
                            },
                        )
                        add(SelectionAction("Delete") { confirmBulkDelete = true })
                        if (picked.size < filteredConversations.size) {
                            add(SelectionAction("All") { selection.pickAll(filteredConversations) })
                        }
                    },
                    onClear = { selection.clear() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            } else {
                Box(Modifier.align(Alignment.BottomEnd)) {
                    V3Fab(
                        icon = Icons.Outlined.Edit,
                        contentDescription = "New message",
                        onClick = onNewMessage,
                    )
                }
            }
        }
    }

    menuFor?.let { conversation ->
        InkSheet(
            title = if (conversation.name != null) {
                conversation.name.uppercase()
            } else {
                conversation.shownNumber.uppercase()
            },
            actions = buildList {
                if (conversation.unread > 0) {
                    add(SheetAction("Mark read") { state.markRead(conversation.threadId) })
                } else {
                    add(SheetAction("Mark unread") { state.markUnread(conversation.threadId) })
                }
                add(
                    SheetAction(if (conversation.muted) "Unmute" else "Mute") {
                        state.toggleMute(conversation.threadId)
                    },
                )
                add(SheetAction("Copy number") { clipboard.setText(AnnotatedString(conversation.address)) })
                if (conversation.name == null) {
                    add(SheetAction("Add to contacts") { onNewContact(conversation.address) })
                }
                add(SheetAction("Call") { state.call(conversation.address, conversation.name) })
                add(SheetAction("Block sender", "NUMBER RULE") { state.addRule(conversation.address) })
                add(SheetAction("Delete conversation") { confirmDelete = conversation })
            },
            onDismiss = { menuFor = null },
        )
    }

    confirmDelete?.let { conversation ->
        InkSheet(
            title = "DELETE CONVERSATION",
            actions = listOf(
                SheetAction(
                    "Delete every message",
                    "CANNOT BE UNDONE",
                ) { state.deleteThread(conversation.threadId) },
                SheetAction("Keep it") { },
            ),
            onDismiss = { confirmDelete = null },
        )
    }

    if (confirmBulkDelete && picked.isNotEmpty()) {
        val threads = picked.map { it.threadId }
        InkSheet(
            title = if (threads.size == 1) "DELETE CONVERSATION" else "DELETE ${threads.size} CONVERSATIONS",
            actions = listOf(
                SheetAction("Delete every message", "CANNOT BE UNDONE") {
                    confirmBulkDelete = false
                    state.deleteThreads(threads) { selection.clear() }
                },
                SheetAction("Keep them") { },
            ),
            onDismiss = { confirmBulkDelete = false },
        )
    }

    if (showTools) {
        InkSheet(
            title = "MESSAGE TOOLS",
            actions = buildList {
                add(SheetAction("Search all of Trinity", "CALLS · TEXTS · CONTACTS") {
                    showTools = false
                    onSearch()
                })
                add(SheetAction("Blocking rules", "${rules.ruleCount} ACTIVE") {
                    showTools = false
                    onBlocking()
                })
                add(SheetAction("Spam quarantine", "$quarantined HELD") {
                    showTools = false
                    onReview()
                })
                add(SheetAction("Settings") {
                    showTools = false
                    onSettings()
                })
                if (query.isNotBlank() || filter != MessageFilter.All) {
                    add(SheetAction("Clear search and filters") {
                        query = ""
                        filter = MessageFilter.All
                        showTools = false
                    })
                }
                add(SheetAction("Close") { showTools = false })
            },
            onDismiss = { showTools = false },
        )
    }
}

@Composable
private fun MessagesHeader(
    query: String,
    onQuery: (String) -> Unit,
    filter: MessageFilter,
    onFilter: (MessageFilter) -> Unit,
    unreadCount: Int,
    scheduledCount: Int,
    quarantinedCount: Int,
    onReview: () -> Unit,
    onTools: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        V3Header("Messages")
        V3SearchField(
            value = query,
            onValueChange = onQuery,
            placeholder = "Search messages, contacts, or T9...",
            modifier = Modifier.padding(horizontal = 20.dp),
            trailing = {
                Icon(
                    Icons.Outlined.Tune,
                    contentDescription = "Message tools and filters",
                    tint = Palette.Muted,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(onClickLabel = "Open message tools") { onTools() },
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            V3Chip(
                label = "All",
                selected = filter == MessageFilter.All,
                horizontalPadding = 12.dp,
            ) { onFilter(MessageFilter.All) }
            V3Chip(
                label = "Unread ($unreadCount)",
                selected = filter == MessageFilter.Unread,
                dot = if (unreadCount > 0) Palette.Green else null,
                dotAfter = true,
                horizontalPadding = 12.dp,
            ) { onFilter(MessageFilter.Unread) }
            V3Chip(
                label = "Scheduled ($scheduledCount)",
                selected = filter == MessageFilter.Scheduled,
                leading = Icons.Outlined.Schedule,
                horizontalPadding = 12.dp,
            ) { onFilter(MessageFilter.Scheduled) }
            V3Chip(
                label = "Quarantined ($quarantinedCount)",
                selected = false,
                leading = Icons.Outlined.Shield,
                horizontalPadding = 12.dp,
            ) { onReview() }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableConversationRow(
    conversation: Conversation,
    contact: Person?,
    simTag: String?,
    selecting: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeDelete: () -> Unit,
) {
    // While rows are being picked a sideways drag would fight the selection, so
    // the row is drawn without the swipe wrapper for the duration.
    if (selecting) {
        ConversationRow(conversation, contact, simTag, selected, true, onOpen, onLongPress)
        return
    }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onSwipeDelete()
                false // the row springs back: deleting is confirmed on the sheet
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            // Only while the row is really being dragged: a see-through row would
            // otherwise show DELETE underneath it at rest.
            if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .background(Palette.Wash)
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonoLabel("DELETE", color = Palette.Ink, size = 9)
                }
            }
        },
    ) {
        ConversationRow(conversation, contact, simTag, false, false, onOpen, onLongPress)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: Conversation,
    contact: Person?,
    simTag: String?,
    selected: Boolean,
    selecting: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(78.dp)
            .background(Palette.Bone)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V3Avatar(
            initials = contact?.initials ?: conversation.initials,
            photoUri = contact?.photoUri,
            size = 46,
        )
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    conversation.name ?: contact?.name ?: conversation.shownNumber,
                    color = Palette.Ink,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (conversation.unread > 0) {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(7.dp).background(Palette.Green, CircleShape))
                }
                if (contact?.starred == true) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "Favourite",
                        tint = Palette.Amber,
                        modifier = Modifier.size(14.dp),
                    )
                }
                conversation.rule?.takeIf { !it.hidesSender }?.let { flag ->
                    Spacer(Modifier.width(6.dp))
                    MonoLabel(
                        if (flag.kind == RuleHit.Kind.KEYWORD) "KEYWORD" else "COMBINED",
                        color = Palette.Muted,
                        size = 7,
                    )
                }
                if (conversation.muted) {
                    Spacer(Modifier.width(6.dp))
                    MonoLabel("MUTED", color = Palette.Faint, size = 7)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                buildString {
                    if (conversation.lastOutgoing) append("You: ")
                    append(conversation.snippet.ifBlank { "(no text)" })
                },
                fontSize = 13.sp,
                color = if (conversation.unread > 0) Palette.Ink else Palette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                relativeStamp(conversation.date),
                fontSize = 11.5.sp,
                color = Palette.Muted,
                maxLines = 1,
            )
            if (simTag != null || conversation.isMms || conversation.unread > 0) {
                Spacer(Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (conversation.isMms) {
                        Icon(
                            Icons.Outlined.AttachFile,
                            contentDescription = "Multimedia message",
                            tint = Palette.Muted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (simTag != null) SimBadge(simTag)
                    if (conversation.unread > 0) {
                        Box(
                            Modifier.size(20.dp).background(Palette.Ink, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                conversation.unread.toString(),
                                color = Palette.Bone,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
        if (selecting) {
            Spacer(Modifier.width(10.dp))
            SelectionMark(selected)
        }
    }
}

@Composable
private fun MessageDivider() {
    Box(Modifier.padding(start = 81.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.LineSoft))
    }
}

@Composable
private fun SimBadge(tag: String) {
    Box(
        Modifier
            .width(18.dp)
            .height(17.dp)
            .background(Palette.Muted, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            tag.removePrefix("SIM "),
            color = Palette.Bone,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ScheduledConversationRow(
    entry: ScheduledMessage,
    contact: Person?,
    simTag: String?,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(78.dp)
            .background(Palette.Bone)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V3Avatar(
            initials = contact?.initials ?: "#",
            photoUri = contact?.photoUri,
            size = 46,
        )
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    contact?.name ?: formatNumber(entry.address),
                    color = Palette.Ink,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (contact?.starred == true) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "Favourite",
                        tint = Palette.Amber,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "[Scheduled: ${scheduledWhen(entry.sendAt)}] ${entry.body.ifBlank { "(no text)" }}",
                fontSize = 13.sp,
                color = Palette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "Scheduled",
                fontSize = 11.5.sp,
                color = Palette.Muted,
                maxLines = 1,
            )
            if (simTag != null) {
                Spacer(Modifier.height(5.dp))
                SimBadge(simTag)
            }
        }
    }
}

@Composable
private fun QuarantineRow(
    count: Int,
    preview: String?,
    date: Long,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .background(Palette.RedWash, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Shield,
                contentDescription = null,
                tint = Palette.Red,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Spam Quarantine ($count messages)",
                color = Palette.Ink,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (preview.isNullOrBlank()) {
                    "Hidden by your blocking rules"
                } else {
                    "Blocked: \"$preview\""
                },
                fontSize = 13.sp,
                color = Palette.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "$count blocked texts",
                fontSize = 11.5.sp,
                color = Palette.Red,
            )
        }
        if (date > 0L) {
            Spacer(Modifier.width(10.dp))
            Text(
                relativeStamp(date),
                fontSize = 11.5.sp,
                color = Palette.Muted,
                maxLines = 1,
            )
        }
    }
}

private fun scheduledWhen(sendAt: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = sendAt }
    val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
    val dayDelta = target.get(Calendar.DAY_OF_YEAR) - now.get(Calendar.DAY_OF_YEAR)
    val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(sendAt))
    return when {
        sameYear && dayDelta == 0 -> "Today $time"
        sameYear && dayDelta == 1 -> "Tomorrow $time"
        sameYear && dayDelta == -1 -> "Yesterday $time"
        else -> SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(sendAt))
    }
}
