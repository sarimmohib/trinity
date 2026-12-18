package com.sarim.trinity.ui.screens

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallMade
import androidx.compose.material.icons.outlined.CallReceived
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhoneMissed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.runtime.collectAsState
import com.sarim.trinity.R
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.CallEntry
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.ContactChannels
import com.sarim.trinity.data.T9
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.Avatar
import com.sarim.trinity.ui.components.Hairline
import com.sarim.trinity.ui.components.glassBlock
import com.sarim.trinity.ui.components.MonoLabel
import com.sarim.trinity.ui.components.ScreenHeader
import com.sarim.trinity.ui.components.Selection
import com.sarim.trinity.ui.components.SelectionAction
import com.sarim.trinity.ui.components.SelectionBar
import com.sarim.trinity.ui.components.SelectionMark
import com.sarim.trinity.ui.components.InkSheet
import com.sarim.trinity.ui.components.SheetAction
import androidx.compose.material.icons.outlined.Search
import com.sarim.trinity.ui.dayKey
import com.sarim.trinity.ui.dayLabel
import com.sarim.trinity.ui.formatNumber
import com.sarim.trinity.ui.relativeStamp
import com.sarim.trinity.ui.theme.Palette
import com.sarim.trinity.ui.v3.V3Avatar
import com.sarim.trinity.ui.v3.V3Chip
import com.sarim.trinity.ui.v3.V3Fab
import com.sarim.trinity.ui.v3.V3Header
import com.sarim.trinity.ui.v3.V3SearchField
import com.sarim.trinity.ui.v3.V3SectionLabel
import com.sarim.trinity.ui.v3.V3
import androidx.compose.material3.IconButton

/**
 * A run of calls from the same number, collapsed into one row. Never edited once built;
 * saying so is what lets an unchanged row be skipped instead of redrawn.
 */
@Immutable
private data class CallGroup(
    val entry: CallEntry,
    val count: Int,
    /** Every log row behind this line, so deleting the run deletes all of it. */
    val ids: List<Long> = listOf(entry.id),
) {
    val missed: Boolean get() = entry.missed
}

private enum class CallFilter { All, Missed, SpamBlocked, Outgoing }

@Composable
fun CallsScreen(
    state: TrinityState,
    onOpenDialpad: () -> Unit,
    onOpenDetail: (CallEntry) -> Unit,
    onSearch: () -> Unit,
    onBlocking: () -> Unit,
    onSettings: () -> Unit,
) {
    // Re-read the phone's log every time this tab comes back into view, so a call
    // that just ended is already at the top.
    LaunchedEffect(Unit) { state.refreshIfStale() }

    val rules by state.blockStore.rules.collectAsState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    // WhatsApp is offered on every call row only where there is an app to take it.
    val whatsapp = remember { ContactChannels.installed(context) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(CallFilter.All) }
    var copied by remember { mutableStateOf<String?>(null) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { query = it }
    }
    val selection = remember { Selection<CallGroup> { it.entry.id } }
    var confirmBulkDelete by remember { mutableStateOf(false) }

    val blockedCount = remember(state.calls) { state.calls.count { it.rule != null } }
    val missedCount = remember(state.calls) { state.calls.count { it.missed } }
    val needle = query.trim()
    val hideMatched = rules.hideMatchedCalls
    // Filtered and collapsed once per call list, rule switch or query — not on every
    // recomposition, which a selection change or the copied note also causes.
    val groups = remember(state.calls, hideMatched, needle, filter) {
        val needleDigits = needle.filter { it.isDigit() }
        collapse(
            state.calls
                .filter { entry ->
                    when (filter) {
                        CallFilter.SpamBlocked -> entry.rule != null
                        CallFilter.All -> hideMatched || entry.rule == null
                        CallFilter.Missed -> (hideMatched || entry.rule == null) && entry.missed
                        CallFilter.Outgoing -> (hideMatched || entry.rule == null) && entry.outgoing
                    }
                }
                .filter { entry ->
                    // A name query must actually match the name: comparing against an empty
                    // digit string matched every row, so the field looked broken.
                    needle.isEmpty() ||
                        entry.displayName.contains(needle, ignoreCase = true) ||
                        (needleDigits.isNotEmpty() &&
                            entry.number.filter { it.isDigit() }.contains(needleDigits)) ||
                        (T9.isT9NameQuery(needle) && T9.matchName(needle, entry.displayName) != null)
                },
        )
    }
    val allGroups = remember(groups) { groups.flatMap { it.second } }
    val picked = if (selection.active) allGroups.filter { selection.contains(it) } else emptyList()

    // Back drops the selection before it leaves the tab.
    androidx.activity.compose.BackHandler(enabled = selection.active) { selection.clear() }

    Column(Modifier.fillMaxSize()) {
        V3Header(title = "Recents")

        V3SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search calls, numbers, or T9...",
            modifier = Modifier.padding(horizontal = 20.dp),
            trailing = {
                Icon(
                    Icons.Outlined.Mic,
                    contentDescription = "Search calls by voice",
                    tint = Palette.Muted,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable {
                            runCatching {
                                speech.launch(
                                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                        .putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                        ),
                                )
                            }
                        },
                )
            },
        )

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            V3Chip("All Calls", filter == CallFilter.All, horizontalPadding = 12.dp) { filter = CallFilter.All }
            V3Chip("Missed", filter == CallFilter.Missed, dot = V3.Red, horizontalPadding = 12.dp) { filter = CallFilter.Missed }
            V3Chip("Spam / Blocked", filter == CallFilter.SpamBlocked, horizontalPadding = 12.dp) { filter = CallFilter.SpamBlocked }
            V3Chip("Outgoing", filter == CallFilter.Outgoing, horizontalPadding = 12.dp) { filter = CallFilter.Outgoing }
        }

        if (copied != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.Wash)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                MonoLabel("COPIED · ${copied}", color = Palette.Ink, size = 8)
            }
            Hairline()
        }

        if (groups.isEmpty()) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                Text(
                    when {
                        query.isNotBlank() -> "No calls match \"$query\"."
                        filter == CallFilter.Missed -> "No missed calls."
                        filter == CallFilter.SpamBlocked -> "No blocked calls."
                        filter == CallFilter.Outgoing -> "No outgoing calls."
                        else -> "No call history yet."
                    },
                    color = V3.Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (query.isNotBlank()) "Try a name or part of the number." else "Calls show up here, newest first.",
                    color = V3.Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    bottom = if (selection.active) 132.dp else 96.dp,
                ),
            ) {
            groups.forEach { (day, items) ->
                item(key = "day-$day", contentType = "day") {
                    DayHeader(
                        date = items.firstOrNull()?.entry?.date ?: 0L,
                        calls = items.sumOf { it.count },
                        numbers = items.size,
                    )
                }
                items(
                    items.size,
                    // The newest call of a run is unique to it, so a row keeps its state
                    // and its layout when the list above it changes.
                    key = { index -> items[index].entry.id },
                    contentType = { "call" },
                ) { index ->
                    val group = items[index]
                    CallRow(
                        group = group,
                        contacts = state.contacts,
                        selecting = selection.active,
                        selected = selection.contains(group),
                        onClick = {
                            if (selection.active) selection.toggle(group)
                            else state.call(group.entry.number, group.entry.name)
                        },
                        onLongPress = { selection.start(group) },
                        onDetail = { onOpenDetail(group.entry) },
                        onWhatsApp = if (whatsapp) {
                            {
                                ContactChannels.chatIntent(group.entry.number)?.let { intent ->
                                    runCatching {
                                        context.startActivity(
                                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        // The dial pad action floats over the glass rows, not on a bar of its own.
        // While calls are picked the selection bar sits in its place instead.
        if (selection.active) {
            SelectionBar(
                count = picked.size,
                actions = buildList {
                    if (picked.size == 1) {
                        add(SelectionAction("Info") { onOpenDetail(picked.first().entry) })
                        if (whatsapp) {
                            val entry = picked.first().entry
                            if (ContactChannels.chatIntent(entry.number) != null) {
                                add(SelectionAction("WhatsApp") {
                                    ContactChannels.chatIntent(entry.number)?.let { intent ->
                                        runCatching {
                                            context.startActivity(
                                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }
                                    }
                                })
                            }
                        }
                    }
                    add(
                        SelectionAction("Copy") {
                            clipboard.setText(
                                AnnotatedString(picked.joinToString("\n") { it.entry.number }),
                            )
                            copied = if (picked.size == 1) {
                                formatNumber(picked.first().entry.number)
                            } else {
                                "${picked.size} NUMBERS"
                            }
                            selection.clear()
                        },
                    )
                    add(
                        SelectionAction("Block") {
                            picked.forEach { state.addRule(it.entry.number) }
                            selection.clear()
                        },
                    )
                    add(SelectionAction("Delete") { confirmBulkDelete = true })
                    if (picked.size < allGroups.size) {
                        add(SelectionAction("All") { selection.pickAll(allGroups) })
                    }
                },
                onClear = { selection.clear() },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            Box(Modifier.align(Alignment.BottomEnd)) {
                V3Fab(
                    icon = Icons.Outlined.Dialpad,
                    contentDescription = "Open the dialer",
                    onClick = onOpenDialpad,
                )
            }
        }
        }
    }

    if (confirmBulkDelete && picked.isNotEmpty()) {
        val ids = picked.flatMap { it.ids }
        InkSheet(
            title = if (ids.size == 1) "DELETE CALL" else "DELETE ${ids.size} CALLS",
            actions = listOf(
                SheetAction("Delete from the log", "CANNOT BE UNDONE") {
                    confirmBulkDelete = false
                    state.deleteCalls(ids) { selection.clear() }
                },
                SheetAction("Keep them") { },
            ),
            onDismiss = { confirmBulkDelete = false },
        )
    }
}

@Composable
private fun DayHeader(date: Long, calls: Int, numbers: Int) {
    V3SectionLabel(
        dayLabel(date),
        modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 8.dp),
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CallRow(
    group: CallGroup,
    contacts: List<Person>,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onDetail: () -> Unit,
    onWhatsApp: (() -> Unit)?,
) {
    val entry = group.entry
    val person = remember(entry.number, contacts) {
        contacts.firstOrNull { contact ->
            contact.allNumbers.any { BlockMatcher.sameNumber(it.number, entry.number) }
        }
    }
    val blocked = entry.rule != null
    val numberLabel = person?.allNumbers
        ?.firstOrNull { BlockMatcher.sameNumber(it.number, entry.number) }
        ?.label?.trim()?.lowercase()?.replaceFirstChar { it.uppercase() }
        .orEmpty()
    val shape = RoundedCornerShape(20.dp)
    val line = buildString {
        append(callStamp(entry.date))
        if (blocked) {
            append(" · BLOCKED")
            entry.rule?.let { append(" · "); append(ruleTag(it)) }
        } else {
            append(" · ")
            append(
                if (entry.missed) "Missed" else if (entry.outgoing) "Outgoing" else "Incoming",
            )
            if (group.count > 1) append(" (${group.count} calls)")
            if (entry.missed) {
                if (numberLabel.isNotBlank()) {
                    append(" · ")
                    append(numberLabel)
                }
            } else if (entry.durationSeconds > 0L) {
                append(" · ")
                append("${entry.durationSeconds / 60}m ${entry.durationSeconds % 60}s")
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .shadow(
                1.5.dp,
                shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.10f),
            )
            .clip(shape)
            .background(V3.Surface)
            .border(
                if (selected) 1.6.dp else 1.dp,
                if (selected) V3.Ink else V3.LineSoft,
                shape,
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(start = 14.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (blocked) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(V3.Red),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Shield,
                    contentDescription = "Blocked",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            V3Avatar(
                initials = person?.initials ?: entry.initials,
                photoUri = person?.photoUri,
                size = 44,
                background = if (entry.missed) V3.RedWash else V3.SlateWash,
                contentColor = if (entry.missed) V3.Red else V3.Ink,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.name ?: formatNumber(entry.number),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (entry.missed || blocked) V3.Red else V3.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (person?.starred == true) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "Favourite",
                        tint = Color(0xFFB3A384),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                line,
                fontSize = 11.5.sp,
                color = if (blocked) V3.Red else V3.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val tags = buildList {
                if (blocked) add("Spam detected" to true)
                entry.simLabel?.takeIf { it.isNotBlank() }?.let { add(it to false) }
            }
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tags.forEach { (text, danger) ->
                        if (danger) SmallTag(text) else Text(text, fontSize = 10.sp, color = V3.Muted)
                    }
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        if (selecting) {
            SelectionMark(selected)
        } else if (!blocked) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Phone,
                    contentDescription = "Call",
                    tint = if (entry.missed) V3.Red else V3.Muted,
                    modifier = Modifier.size(20.dp),
                )
                if (entry.missed) {
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = "Call details",
                        tint = V3.Muted,
                        modifier = Modifier.size(19.dp).clickable { onDetail() },
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallTag(text: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(V3.RedWash)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(text, fontSize = 10.sp, color = V3.Red, maxLines = 1)
    }
}

/** "10:14 AM", "Yesterday, 5:45 PM", then "Dec 3, 5:45 PM" — a time is always shown. */
private fun callStamp(millis: Long): String {
    val zone = ZoneId.systemDefault()
    val stamp = Instant.ofEpochMilli(millis).atZone(zone)
    val today = LocalDate.now(zone)
    val time = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    return when (stamp.toLocalDate()) {
        today -> stamp.format(time)
        today.minusDays(1) -> "Yesterday, " + stamp.format(time)
        else -> stamp.format(DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault()))
    }
}

private fun ruleTag(rule: com.sarim.trinity.data.RuleHit): String = when (rule.kind) {
    com.sarim.trinity.data.RuleHit.Kind.NAME -> "Name rule"
    com.sarim.trinity.data.RuleHit.Kind.NUMBER -> "Number rule"
    com.sarim.trinity.data.RuleHit.Kind.KEYWORD -> "Keyword rule"
    com.sarim.trinity.data.RuleHit.Kind.COMBO -> "Combined rule"
    com.sarim.trinity.data.RuleHit.Kind.COMBO_TEXT -> "Text rule"
}

private val CallEntry.kind: String
    get() = when {
        missed -> "Missed"
        outgoing -> "Outgoing"
        else -> "Incoming"
    }

/** Newest-first runs of the same number become one row, keeping the latest call. */
private fun collapse(entries: List<CallEntry>): List<Pair<Long, List<CallGroup>>> {
    val byDay = LinkedHashMap<Long, MutableList<CallGroup>>()
    for (entry in entries) {
        val day = dayKey(entry.date)
        val bucket = byDay.getOrPut(day) { mutableListOf() }
        val last = bucket.lastOrNull()
        if (last != null && sameTarget(last.entry, entry)) {
            bucket[bucket.lastIndex] = last.copy(
                count = last.count + 1,
                ids = last.ids + entry.id,
            )
        } else {
            bucket += CallGroup(entry, 1)
        }
    }
    return byDay.entries.map { it.key to it.value.toList() }
}

/** "1 CALL" / "2 CALLS", so the header never reads "1 calls". */
private fun plural(count: Int, word: String): String =
    if (count == 1) "$count $word" else "$count ${word}S"

private fun sameTarget(a: CallEntry, b: CallEntry): Boolean {
    val digitsA = a.number.filter { it.isDigit() }
    val digitsB = b.number.filter { it.isDigit() }
    return digitsA.isNotEmpty() && digitsA == digitsB
}
