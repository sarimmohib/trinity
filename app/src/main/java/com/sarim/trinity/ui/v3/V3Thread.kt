package com.sarim.trinity.ui.v3

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.Conversation
import com.sarim.trinity.data.Message
import com.sarim.trinity.data.MessageState
import com.sarim.trinity.data.PendingMessage
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.ScheduledMessage
import com.sarim.trinity.data.formatDisplayNumber
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.PersonAvatar
import com.sarim.trinity.ui.dayKey
import com.sarim.trinity.ui.dayLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface Row {
    data class Day(val label: String, val key: Long) : Row
    data class Scheduled(val entry: ScheduledMessage) : Row
    data class Msg(val message: Message) : Row
    data object Held : Row
}

@Composable
fun V3ThreadScreen(
    state: TrinityState,
    conversation: Conversation,
    highlightId: Long? = null,
    onBack: () -> Unit,
    onBlocking: () -> Unit,
    onQuarantine: () -> Unit,
    onOpenPerson: (Person) -> Unit,
) {
    val live = state.conversations.firstOrNull { it.threadId == conversation.threadId } ?: conversation
    val person: Person? = remember(state.contacts, live.address) {
        state.contacts.firstOrNull { p -> p.allNumbers.any { BlockMatcher.sameNumber(it.number, live.address) } }
    }
    var draft by remember(live.threadId) { mutableStateOf(state.draftFor(live.threadId)) }
    var menu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val all = remember(state.messages, state.pending, live.address) { state.threadMessages(live.address) }
    val scheduledHere = remember(state.pending, live.address) {
        state.scheduled().filter { BlockMatcher.sameNumber(it.address, live.address) }.sortedBy { it.sendAt }
    }
    val heldHere = remember(state.held, live.address) {
        state.held.filter { entry -> BlockMatcher.sameNumber(entry.address, live.address) }
    }
    val rows = remember(all, scheduledHere, heldHere) { buildRows(all, scheduledHere, heldHere.isNotEmpty()) }

    LaunchedEffect(live.threadId) {
        state.refreshScheduled()
        state.openThread(live)
    }
    LaunchedEffect(rows.size) {
        if (rows.isNotEmpty()) listState.scrollToItem(rows.lastIndex)
    }
    LaunchedEffect(highlightId, rows.size) {
        if (highlightId == null) return@LaunchedEffect
        val index = rows.indexOfFirst { it is Row.Msg && it.message.id == highlightId }
        if (index >= 0) listState.animateScrollToItem(index)
    }

    fun leave() {
        state.setDraft(live.threadId, draft)
        state.closeThread()
        onBack()
    }

    BackHandler { leave() }

    Column(Modifier.fillMaxSize().imePadding()) {
        ThreadHeader(
            conversation = live,
            person = person,
            simLabel = state.sendSimLabel(),
            menuOpen = menu,
            onMenu = { menu = !menu },
            onBack = { leave() },
            onCall = { state.call(live.address, person?.name) },
            onMute = { state.toggleMute(live.threadId) },
            onBlock = onBlocking,
            onContact = { person?.let(onOpenPerson) },
        )

        Box(Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                rows.forEach { row ->
                    when (row) {
                        is Row.Day -> item(key = "day-" + row.key) { DayPill(row.label) }
                        is Row.Scheduled -> item(key = "scheduled-" + row.entry.id) {
                            ScheduledCard(row.entry, state)
                        }
                        is Row.Msg -> item(key = "msg-" + row.message.id) {
                            MessageBubble(
                                message = row.message,
                                highlighted = row.message.id == highlightId,
                                pending = state.pending.firstOrNull { it.localId == -row.message.id },
                                onRetry = state::retryPending,
                            )
                        }
                        Row.Held -> item(key = "held") {
                            HeldCard(count = heldHere.size, onClick = onQuarantine)
                        }
                    }
                }
            }
        }

        Composer(
            value = draft,
            onChange = { draft = it },
            onSend = {
                val text = draft.trim()
                if (text.isNotEmpty()) {
                    state.sendMessage(live.address, text)
                    draft = ""
                    state.setDraft(live.threadId, "")
                }
            },
        )
    }
}

@Composable
private fun ThreadHeader(
    conversation: Conversation,
    person: Person?,
    simLabel: String?,
    menuOpen: Boolean,
    onMenu: () -> Unit,
    onBack: () -> Unit,
    onCall: () -> Unit,
    onMute: () -> Unit,
    onBlock: () -> Unit,
    onContact: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(V3.Screen)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = V3.Ink, modifier = Modifier.size(22.dp))
            }
            PersonAvatar(conversation.initials, person?.photoUri, size = 40)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        conversation.name ?: formatDisplayNumber(conversation.address),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = V3.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (conversation.muted) {
                        Spacer(Modifier.width(5.dp))
                        Icon(Icons.Outlined.NotificationsOff, contentDescription = "Muted", tint = V3.Muted, modifier = Modifier.size(13.dp))
                    }
                }
                Text(
                    buildString {
                        append(if (person != null) "Mobile" else formatDisplayNumber(conversation.address))
                        if (!simLabel.isNullOrBlank()) {
                            append(" · ")
                            append(simLabel.replace("SIM · ", ""))
                        }
                    },
                    fontSize = 11.5.sp,
                    color = V3.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.size(38.dp).clip(CircleShape).clickable { onCall() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Phone, contentDescription = "Call", tint = V3.Ink, modifier = Modifier.size(20.dp))
            }
            Box {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).clickable { onMenu() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "More", tint = V3.Ink, modifier = Modifier.size(21.dp))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = onMenu,
                ) {
                    if (person != null) {
                        DropdownMenuItem(
                            text = { Text("View contact", fontSize = 14.sp) },
                            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = V3.Muted) },
                            onClick = { onMenu(); onContact() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (conversation.muted) "Unmute conversation" else "Mute conversation", fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Outlined.NotificationsOff, contentDescription = null, tint = V3.Muted) },
                        onClick = { onMenu(); onMute() },
                    )
                    DropdownMenuItem(
                        text = { Text("Blocking rules", fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Outlined.Block, contentDescription = null, tint = V3.Muted) },
                        onClick = { onMenu(); onBlock() },
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(V3.Line))
    }
}

@Composable
private fun DayPill(label: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center) {
        Box(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(V3.SlateWash)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                label,
                fontFamily = V3.Mono,
                fontSize = 9.sp,
                letterSpacing = 1.2.sp,
                color = V3.Muted,
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: Message,
    highlighted: Boolean,
    pending: PendingMessage?,
    onRetry: (PendingMessage) -> Unit,
) {
    val outgoing = message.outgoing
    Column(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
    ) {
        Box(
            Modifier
                .widthIn(max = 292.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (outgoing) 18.dp else 5.dp,
                        bottomEnd = if (outgoing) 5.dp else 18.dp,
                    ),
                )
                .background(if (outgoing) V3.Green else V3.Surface)
                .border(
                    if (highlighted) 2.dp else if (outgoing) 0.dp else 1.dp,
                    if (highlighted) V3.Amber else V3.Line,
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (outgoing) 18.dp else 5.dp,
                        bottomEnd = if (outgoing) 5.dp else 18.dp,
                    ),
                )
                .clickable(enabled = pending != null && message.state == MessageState.FAILED) {
                    pending?.let(onRetry)
                }
                .padding(horizontal = 13.dp, vertical = 9.dp),
        ) {
            Column {
                if (message.attachmentUri != null) {
                    Attachment(message.attachmentUri)
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    message.body,
                    color = if (outgoing) Color.White else V3.Ink,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        timeOf(message.date),
                        fontSize = 9.5.sp,
                        color = if (outgoing) Color.White.copy(alpha = 0.72f) else V3.Faint,
                    )
                    if (outgoing) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            when (message.state) {
                                MessageState.SENDING -> "Sending…"
                                MessageState.FAILED -> "Not sent · tap to retry"
                                else -> "Sent"
                            },
                            fontSize = 9.5.sp,
                            color = if (message.state == MessageState.FAILED) Color(0xFFFFD9D2) else Color.White.copy(alpha = 0.72f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Attachment(uri: String) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }
    Box(
        Modifier
            .width(210.dp)
            .height(150.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFE9EEE9)),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Picture message",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Icons.Outlined.Image, contentDescription = null, tint = V3.Muted, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun ScheduledCard(entry: ScheduledMessage, state: TrinityState) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFFFF8EA))
            .border(1.dp, Color(0xFFF0E1C2), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = V3.Amber, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Scheduled · " + scheduleStamp(entry.sendAt),
                fontFamily = V3.Mono,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp,
                color = V3.Amber,
            )
            Spacer(Modifier.height(3.dp))
            Text(entry.body, fontSize = 13.5.sp, color = V3.Ink, lineHeight = 18.sp)
            if (entry.lastError != null) {
                Spacer(Modifier.height(2.dp))
                Text(entry.lastError, fontSize = 10.5.sp, color = V3.Red)
            }
        }
        Text(
            "CANCEL",
            fontFamily = V3.Mono,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp,
            color = V3.Muted,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { state.cancelScheduled(entry.id) }
                .padding(horizontal = 7.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun HeldCard(count: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(V3.GreenWash)
            .border(1.dp, Color(0xFFCBEBDA), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Shield, contentDescription = null, tint = V3.Green, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                count.toString() + " " + (if (count == 1) "text" else "texts") + " held by Trinity Shield",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = V3.Ink,
            )
            Text("Review held messages", fontSize = 11.5.sp, color = V3.Muted)
        }
        Icon(Icons.Outlined.Shield, contentDescription = null, tint = V3.Green, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun Composer(value: String, onChange: (String) -> Unit, onSend: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(V3.Screen)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(V3.Line))
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(23.dp))
                    .background(V3.Surface)
                    .border(1.dp, V3.Line, RoundedCornerShape(23.dp))
                    .padding(horizontal = 16.dp, vertical = 13.dp),
            ) {
                if (value.isEmpty()) {
                    Text("Text message", fontSize = 15.sp, color = V3.Faint)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    textStyle = TextStyle(fontSize = 15.sp, color = V3.Ink),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send,
                    ),
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(8.dp))
            val enabled = value.isNotBlank()
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (enabled) V3.Green else V3.SlateWash)
                    .clickable(enabled = enabled) { onSend() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Send",
                    tint = if (enabled) Color.White else V3.Muted,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

private fun buildRows(messages: List<Message>, scheduled: List<ScheduledMessage>, hasHeld: Boolean): List<Row> {
    val out = ArrayList<Row>()
    var lastDay = Long.MIN_VALUE
    messages.forEach { message ->
        val key = dayKey(message.date)
        if (key != lastDay) {
            out += Row.Day(dayLabel(message.date), key)
            lastDay = key
        }
        out += Row.Msg(message)
    }
    scheduled.forEach { out += Row.Scheduled(it) }
    if (hasHeld) out += Row.Held
    return out
}

private fun timeOf(millis: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(millis))

private fun scheduleStamp(millis: Long): String {
    val date = Date(millis)
    return SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(date)
}
