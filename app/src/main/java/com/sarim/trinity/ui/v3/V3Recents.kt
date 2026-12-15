package com.sarim.trinity.ui.v3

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.automirrored.outlined.CallMissed
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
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
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.CallEntry
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.RuleHit
import com.sarim.trinity.data.T9
import com.sarim.trinity.data.formatDisplayNumber
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.PersonAvatar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class CallFilter(val label: String) {
    All("All Calls"),
    Missed("Missed"),
    Blocked("Spam / Blocked"),
    Outgoing("Outgoing"),
}

private data class CallSection(val label: String, val calls: List<CallEntry>)

@Composable
fun V3RecentsScreen(
    state: TrinityState,
    onOpenDetail: (CallEntry) -> Unit,
    onDialpad: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CallFilter.All) }
    val contactsByNumber = remember(state.contacts) { state.contacts }

    val filtered = remember(state.calls, query, filter) {
        val q = query.trim()
        state.calls.filter { call ->
            val matchesFilter = when (filter) {
                CallFilter.All -> true
                CallFilter.Missed -> call.missed
                CallFilter.Blocked -> call.rule != null
                CallFilter.Outgoing -> call.outgoing
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            val nameMatch = call.name?.contains(q, ignoreCase = true) == true
            val t9 = T9.rankCall(q, call) != null
            nameMatch || t9 || formatDisplayNumber(call.number).contains(q, ignoreCase = true)
        }
    }
    val sections = remember(filtered) { sectionCalls(filtered) }

    Column(Modifier.fillMaxSize()) {
        V3Header("Recents")
        Box(Modifier.padding(horizontal = 20.dp)) {
            V3SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search calls, numbers, or T9...",
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CallFilter.entries.forEach { item ->
                V3Chip(
                    label = item.label,
                    selected = filter == item,
                    dot = if (item == CallFilter.Missed) V3.Red else null,
                ) { filter = item }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f)) {
            LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                sections.forEach { section ->
                    item(key = "day-" + section.label) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Mono(section.label, size = 10, spacing = 1.5f)
                            Spacer(Modifier.width(12.dp))
                            Box(Modifier.weight(1f).height(1.dp).background(V3.LineSoft))
                        }
                    }
                    items(section.calls, key = { it.id }) { call ->
                        val person = contactsByNumber.firstOrNull { p ->
                            p.allNumbers.any { BlockMatcher.sameNumber(it.number, call.number) }
                        }
                        CallRow(
                            call = call,
                            person = person,
                            onCall = { state.call(call.number, call.name) },
                            onInfo = { onOpenDetail(call) },
                        )
                    }
                }
                if (sections.isEmpty()) {
                    item { EmptyCalls() }
                }
            }
            Box(Modifier.align(Alignment.BottomEnd)) {
                V3Fab(Icons.Outlined.Dialpad, "Dialpad", onDialpad)
            }
        }
    }
}

@Composable
private fun CallRow(
    call: CallEntry,
    person: Person?,
    onCall: () -> Unit,
    onInfo: () -> Unit,
) {
    val blocked = call.rule != null
    val missed = call.missed
    val accent = if (blocked || missed) V3.Red else V3.Ink
    val initials = person?.initials ?: call.initials
    val name = call.name ?: person?.name ?: formatDisplayNumber(call.number)
    val shape = RoundedCornerShape(16.dp)

    Row(
        Modifier
            .fillMaxWidth()
            .shadow(1.dp, shape, clip = false)
            .clip(shape)
            .background(if (blocked) Color(0xFFFDF3F1) else V3.Surface)
            .border(1.dp, if (blocked) Color(0xFFF3D9D4) else V3.Line, shape)
            .clickable { onInfo() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (blocked) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(V3.Red),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
            }
        } else {
            PersonAvatar(initials, person?.photoUri, size = 44)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (person?.starred == true) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Outlined.Star, contentDescription = "Favorite", tint = V3.Amber, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                callSummary(call),
                fontSize = 12.5.sp,
                color = V3.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (call.simLabel != null) {
                    Tag(call.simLabel, if (blocked) V3.Red else V3.Muted)
                    Spacer(Modifier.width(6.dp))
                }
                if (blocked) {
                    Tag("Spam detected", V3.Red)
                    Spacer(Modifier.width(6.dp))
                }
                if (call.rule != null) {
                    Text(
                        ruleLabel(call.rule.kind),
                        fontSize = 10.sp,
                        color = V3.Red,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(38.dp).clip(CircleShape).clickable { onCall() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when {
                    blocked || missed -> Icons.AutoMirrored.Outlined.CallMissed
                    call.outgoing -> Icons.AutoMirrored.Outlined.CallMade
                    else -> Icons.AutoMirrored.Outlined.CallReceived
                },
                contentDescription = "Call back",
                tint = if (blocked || missed) V3.Red else V3.Muted,
                modifier = Modifier.size(20.dp),
            )
        }
        if (blocked) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).clickable { onInfo() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Info, contentDescription = "Details", tint = V3.Muted, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Row(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text.uppercase(), fontFamily = V3.Mono, fontSize = 8.sp, letterSpacing = 0.8.sp, color = color)
    }
}

private fun ruleLabel(kind: RuleHit.Kind): String = when (kind) {
    RuleHit.Kind.NAME -> "Name rule"
    RuleHit.Kind.NUMBER -> "Number rule"
    RuleHit.Kind.KEYWORD -> "Keyword rule"
    RuleHit.Kind.COMBO -> "Combined rule"
    RuleHit.Kind.COMBO_TEXT -> "Combined text rule"
}

private fun callSummary(call: CallEntry): String {
    val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(call.date))
    val kind = when {
        call.rule != null -> "Blocked"
        call.missed -> "Missed"
        call.outgoing -> "Outgoing"
        else -> "Incoming"
    }
    val duration = if (call.durationSeconds > 0) {
        " · " + (call.durationSeconds / 60) + "m " + (call.durationSeconds % 60) + "s"
    } else {
        ""
    }
    return time + " · " + kind + duration
}

private fun sectionCalls(calls: List<CallEntry>): List<CallSection> {
    val groups = LinkedHashMap<String, MutableList<CallEntry>>()
    calls.forEach { call ->
        val label = dayLabel(call.date)
        groups.getOrPut(label) { ArrayList() }.add(call)
    }
    return groups.map { (label, list) -> CallSection(label, list) }
}

private fun dayLabel(millis: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
    val dayOfYear = now.get(Calendar.DAY_OF_YEAR)
    val thenDay = then.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayOfYear == thenDay -> "TODAY"
        sameYear && dayOfYear - thenDay == 1 -> "YESTERDAY"
        sameYear -> SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(millis)).uppercase()
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis)).uppercase()
    }
}

@Composable
private fun EmptyCalls() {
    Column(
        Modifier.fillMaxWidth().padding(top = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.Phone, contentDescription = null, tint = V3.Faint, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(12.dp))
        Text("No calls here yet", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink)
        Spacer(Modifier.height(4.dp))
        Text("The call log fills in as you make and take calls.", fontSize = 13.sp, color = V3.Muted)
    }
}
