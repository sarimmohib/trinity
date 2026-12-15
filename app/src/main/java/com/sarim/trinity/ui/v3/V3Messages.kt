package com.sarim.trinity.ui.v3

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.trinity.data.Conversation
import com.sarim.trinity.data.formatDisplayNumber
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.PersonAvatar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class MessageFilter { All, Unread, Scheduled, Quarantine }

@Composable
fun V3MessagesScreen(
    state: TrinityState,
    onOpen: (Conversation) -> Unit,
    onNewMessage: () -> Unit,
    onQuarantine: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MessageFilter.All) }
    val conversations = state.conversations
    val held = state.held
    val scheduled = state.scheduled()

    val filtered = remember(conversations, query, filter, scheduled) {
        val q = query.trim()
        conversations.filter { conversation ->
            val inFilter = when (filter) {
                MessageFilter.All -> true
                MessageFilter.Unread -> conversation.unread > 0
                MessageFilter.Scheduled -> scheduled.any { it.address == conversation.address }
                MessageFilter.Quarantine -> conversation.rule != null
            }
            if (!inFilter) return@filter false
            if (q.isEmpty()) return@filter true
            conversation.name?.contains(q, ignoreCase = true) == true ||
                conversation.address.contains(q, ignoreCase = true) ||
                conversation.snippet.contains(q, ignoreCase = true)
        }.sortedByDescending { it.date }
    }

    Column(Modifier.fillMaxSize()) {
        V3Header("Messages")
        Box(Modifier.padding(horizontal = 20.dp)) {
            V3SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search conversations...",
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            V3Chip("All", filter == MessageFilter.All) { filter = MessageFilter.All }
            V3Chip(
                if (state.unreadTotal > 0) "Unread (" + state.unreadTotal + ")" else "Unread",
                filter == MessageFilter.Unread,
                dot = if (filter == MessageFilter.Unread) V3.Green else null,
            ) { filter = MessageFilter.Unread }
            V3Chip(
                if (scheduled.isNotEmpty()) "Scheduled (" + scheduled.size + ")" else "Scheduled",
                filter == MessageFilter.Scheduled,
            ) { filter = MessageFilter.Scheduled }
            V3Chip(
                if (held.isNotEmpty()) "Quarantined (" + held.size + ")" else "Quarantined",
                filter == MessageFilter.Quarantine,
                dot = if (held.isNotEmpty()) V3.Green else null,
            ) { filter = MessageFilter.Quarantine }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (held.isNotEmpty() && (filter == MessageFilter.All || filter == MessageFilter.Quarantine || filter == MessageFilter.Unread)) {
                item(key = "shield") {
                    ShieldRow(
                        count = held.size,
                        latest = held.firstOrNull()?.body.orEmpty(),
                        onClick = onQuarantine,
                    )
                }
            }
            if (scheduled.isNotEmpty() && (filter == MessageFilter.All || filter == MessageFilter.Scheduled)) {
                item(key = "scheduled") {
                    ScheduledRow(scheduled.size)
                }
            }
            var lastLabel = ""
            filtered.forEachIndexed { index, conversation ->
                val label = dayLabel(conversation.date)
                if (label != lastLabel && filter != MessageFilter.Scheduled) {
                    lastLabel = label
                    item(key = "day-" + label + "-" + index) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Mono(label, size = 10, spacing = 1.5f)
                            Spacer(Modifier.width(12.dp))
                            Box(Modifier.weight(1f).height(1.dp).background(V3.LineSoft))
                        }
                    }
                }
                item(key = conversation.threadId) {
                    ConversationRow(
                        conversation = conversation,
                        personPhoto = state.contacts.firstOrNull { contact ->
                            contact.allNumbers.any { it.number == conversation.address }
                        }?.photoUri,
                        onOpen = { onOpen(conversation) },
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 62.dp)
                            .height(1.dp)
                            .background(V3.LineSoft),
                    )
                }
            }
            if (filtered.isEmpty() && !(filter == MessageFilter.Quarantine && held.isNotEmpty())) {
                item { EmptyMessages(filter) }
            }
        }
            Box(Modifier.align(Alignment.BottomEnd)) {
                V3Fab(Icons.Outlined.Edit, "New message", onNewMessage)
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    personPhoto: String?,
    onOpen: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonAvatar(conversation.initials, personPhoto, size = 46)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    conversation.name ?: formatDisplayNumber(conversation.address),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = V3.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (conversation.unread > 0) {
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(7.dp).clip(CircleShape).background(V3.Green))
                }
                if (conversation.rule != null) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Outlined.Shield, contentDescription = "Protected", tint = V3.Green, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    messageTime(conversation.date),
                    fontSize = 11.sp,
                    color = V3.Muted,
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (conversation.lastOutgoing) "You: " else "") + conversation.snippet,
                    fontSize = 13.sp,
                    color = V3.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (conversation.unread > 0) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .height(18.dp)
                            .width(18.dp)
                            .clip(CircleShape)
                            .background(V3.Green),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (conversation.unread > 9) "9+" else conversation.unread.toString(),
                            fontSize = 9.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShieldRow(count: Int, latest: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(V3.RedWash)
            .border(1.dp, Color(0xFFF3D3CD), shape)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(Color(0xFFF7DAD4)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = V3.Red, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Spam Quarantine (" + count + " " + (if (count == 1) "message" else "messages") + ")",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = V3.Ink,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "Blocked: \"" + latest + "\"",
                fontSize = 12.5.sp,
                color = V3.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                count.toString() + " new blocked " + (if (count == 1) "text" else "texts"),
                fontSize = 12.sp,
                color = V3.Red,
                fontWeight = FontWeight.Medium,
            )
        }
        Icon(Icons.Outlined.Shield, contentDescription = null, tint = V3.Red, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ScheduledRow(count: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(V3.Surface)
            .border(1.dp, V3.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = V3.Green, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            count.toString() + " scheduled " + (if (count == 1) "text" else "texts") + " waiting to send",
            fontSize = 13.sp,
            color = V3.Ink,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun EmptyMessages(filter: MessageFilter) {
    Column(
        Modifier.fillMaxWidth().padding(top = 70.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, tint = V3.Faint, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            if (filter == MessageFilter.Quarantine) "Nothing quarantined" else "No messages here",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = V3.Ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (filter == MessageFilter.Quarantine) "Texts held by your rules appear here." else "New conversations show up as texts arrive.",
            fontSize = 13.sp,
            color = V3.Muted,
        )
    }
}

private fun messageTime(millis: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    return if (now.get(Calendar.YEAR) == then.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))
    } else {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
    }
}

private fun dayLabel(millis: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
    return when {
        sameYear && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) -> "TODAY"
        sameYear && now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 -> "YESTERDAY"
        sameYear -> SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(millis)).uppercase()
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis)).uppercase()
    }
}
