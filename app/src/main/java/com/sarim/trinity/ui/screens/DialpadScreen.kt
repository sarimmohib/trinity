package com.sarim.trinity.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.CallEntry
import com.sarim.trinity.data.T9
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.Hairline
import com.sarim.trinity.ui.components.MonoLabel
import com.sarim.trinity.ui.components.glassBlock
import com.sarim.trinity.ui.formatNumber
import com.sarim.trinity.ui.relativeStamp
import com.sarim.trinity.ui.theme.Palette

private val keyRows = listOf(
    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
    listOf("*" to "", "0" to "+", "#" to ""),
)

/** Height of one key row. Never below 64 dp, so a key is always a legal target. */
private val keyRowHeight = 74.dp

private fun accent(index: Int) = Palette.Accents[index % Palette.Accents.size]

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialpadScreen(
    state: TrinityState,
    initialNumber: String = "",
    onBack: () -> Unit,
    onNewContact: (String) -> Unit,
) {
    // The digits live in TrinityState so leaving the pad and coming back keeps them.
    LaunchedEffect(initialNumber) {
        if (initialNumber.isNotBlank()) state.typeDigits(initialNumber)
    }
    val number = state.dialpadNumber
    var lastPasted by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val rules by state.blockStore.rules.collectAsState()
    val digits = number.filter { it.isDigit() }
    val blocked = BlockMatcher.match(null, number, null, rules)
    val emergency = BlockMatcher.isEmergency(number)

    val known = remember(digits, state.contacts) {
        if (digits.length >= 5) {
            state.contacts.firstOrNull { person ->
                person.allNumbers.any { BlockMatcher.sameNumber(it.number, digits) }
            }
        } else {
            null
        }
    }

    val recentMatches = remember(digits, state.calls) {
        if (digits.isEmpty()) {
            emptyList()
        } else {
            val seenNumbers = HashSet<String>()
            T9.filterCalls(digits, state.calls)
                .filter { (entry, _) ->
                    val key = entry.number.filter { it.isDigit() }.ifEmpty { entry.number }
                    seenNumbers.add(key)
                }
                .take(4)
        }
    }

    val contactMatches = remember(digits, state.contacts, known) {
        if (digits.isEmpty()) {
            emptyList()
        } else {
            T9.filterContacts(digits, state.contacts)
                .filter { (person, _) -> person.id != known?.id }
                .take(6)
        }
    }

    fun append(text: String) {
        state.typeDigits(number + text)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("New call", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            Box(
                Modifier
                    .size(34.dp)
                    .glassBlock(accent(0), 17.dp, 1.2f)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = Palette.Ink,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Hairline()

        if (copied) Notice("COPIED · LONG-PRESS A NUMBER TO COPY IT")

        if (blocked != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.Wash)
                    .clickable { state.removeNumber(blocked.value) }
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = Palette.Ink,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Blocked by ${blocked.kind.name.lowercase()} rule",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Palette.Ink,
                    modifier = Modifier.weight(1f),
                )
                MonoLabel("UNBLOCK", color = Palette.Ink, size = 8)
            }
        }

        // Everything between the field and the fixed keypad. T9 and digit suggestions
        // scroll here; when there is nothing to suggest the space simply stays quiet.
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (contactMatches.isNotEmpty()) {
                SectionLabel("CONTACTS · T9")
                contactMatches.forEach { (person, match) ->
                    SuggestionRow(
                        title = highlightIndices(person.name, match.nameMatchIndices),
                        detail = formatNumber(person.number),
                        onFill = { state.typeDigits(person.number) },
                        onCall = { state.call(person.number, person.name) },
                    )
                }
            }
            if (recentMatches.isNotEmpty()) {
                SectionLabel("RECENT CALLS")
                recentMatches.forEach { (entry, match) ->
                    val label = entry.name?.let { highlightIndices(it, match.nameMatchIndices) }
                        ?: AnnotatedString(formatNumber(entry.number))
                    SuggestionRow(
                        title = label,
                        detail = if (entry.missed) {
                            "MISSED · ${relativeStamp(entry.date)}"
                        } else {
                            "${entry.kind} · ${relativeStamp(entry.date)}"
                        },
                        onFill = { state.typeDigits(entry.number) },
                        onCall = { state.call(entry.number, entry.name) },
                    )
                }
            }
            if (lastPasted != null) {
                Spacer(Modifier.height(4.dp))
                MonoLabel(
                    "PASTED · CLEANED TO DIGITS",
                    size = 7,
                    color = Palette.Faint,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }

        Hairline()

        // Who you are about to call, and the digits with their backspace — right
        // above the keypad, where the thumb already is.
        // Fixed heights: the contact name, the warning and the digits all swap inside
        // the same 72 dp block, so the keypad below never moves mid-typing.
        Column(
            Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.height(20.dp), contentAlignment = Alignment.CenterStart) {
                if (known != null) {
                    Text(
                        known.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Palette.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    MonoLabel(
                        when {
                            emergency -> "EMERGENCY · RULES DO NOT APPLY"
                            number.isEmpty() -> "TYPE DIGITS OR SPELL A NAME (T9)"
                            else -> "DIALLING"
                        },
                        size = 8,
                        color = Palette.Faint,
                    )
                }
            }
            Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (number.isEmpty()) "—" else formatNumber(number),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (number.isEmpty()) Palette.Faint else Palette.Ink,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                if (number.isNotEmpty()) {
                                    clipboard.setText(AnnotatedString(number))
                                    copied = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                        ),
                )
                Icon(
                    Icons.Outlined.Backspace,
                    contentDescription = "Delete",
                    tint = Palette.Ink,
                    modifier = Modifier
                        .size(26.dp)
                        .combinedClickable(
                            onClick = {
                                if (number.isNotEmpty()) state.typeDigits(number.dropLast(1))
                            },
                            onLongClick = { state.typeDigits("") },
                        ),
                )
            }
        }
        Hairline()

        if (!state.canPlaceCalls()) {
            Notice("NO TELEPHONY ON THIS DEVICE · A CALL CANNOT CONNECT")
        }

        // The keypad is fixed, not weighted: keys keep one size whether or not
        // suggestions are showing.
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            keyRows.forEach { rowKeys ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(keyRowHeight),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowKeys.forEach { (digit, letters) ->
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(2.dp)
                                .glassBlock(
                                    accent(digit[0].code),
                                    18.dp,
                                    0.8f,
                                )
                                .combinedClickable(
                                    onClick = { append(digit) },
                                    onLongClick = { append(if (digit == "0") "+" else digit) },
                                ),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                digit,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Medium,
                                color = Palette.Ink,
                            )
                            if (letters.isNotEmpty()) {
                                MonoLabel(letters, size = 7, color = Palette.Faint)
                            }
                        }
                    }
                }
            }
        }

        val canCall = number.isNotBlank()
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 16.dp)) {
            // Dual-SIM: pick the line before dialling. Hidden entirely on one SIM.
            if (state.simCards.size >= 2) {
                val chosen = state.selectedSubscription ?: state.defaultSubscription
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.simCards.forEach { card ->
                        val active = chosen == card.subscriptionId
                        Row(
                            Modifier
                                .weight(1f)
                                .height(34.dp)
                                .glassBlock(
                                    if (active) Palette.Green else Palette.Paper,
                                    17.dp,
                                    if (active) 3f else 0.5f,
                                )
                                .clickable {
                                    state.selectSim(if (active) null else card.subscriptionId)
                                },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonoLabel(
                                card.tag,
                                color = if (active) androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer else Palette.Ink,
                                size = 8,
                            )
                            card.carrier?.takeIf { it.isNotBlank() }?.let { carrier ->
                                Spacer(Modifier.width(6.dp))
                                MonoLabel(
                                    carrier.uppercase(),
                                    color = if (active) androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer else Palette.Faint,
                                    size = 7,
                                )
                            }
                        }
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .glassBlock(
                        if (canCall) Palette.Green else Palette.Paper,
                        27.dp,
                        if (canCall) 3f else 0.5f,
                    )
                    .clickable { if (canCall) state.call(number) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Phone,
                    contentDescription = null,
                    tint = if (canCall) androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer else Palette.Faint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                MonoLabel(
                    "CALL",
                    color = if (canCall) androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer else Palette.Faint,
                    size = 11,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedAction("SAVE CONTACT", Icons.Outlined.PersonAdd, Modifier.weight(1f)) {
                    if (digits.isNotEmpty()) onNewContact(number)
                }
                OutlinedAction("PASTE", Icons.Outlined.ContentPaste, Modifier.weight(1f)) {
                    clipboard.getText()?.text?.let { pasted ->
                        lastPasted = pasted
                        state.typeDigits(
                            number + pasted.filter { it.isDigit() || it == '+' || it == '*' || it == '#' },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun highlightIndices(text: String, indices: Set<Int>): AnnotatedString {
    if (indices.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        text.forEachIndexed { idx, ch ->
            if (idx in indices) {
                withStyle(SpanStyle(background = Palette.Ink, color = Palette.Paper)) {
                    append(ch)
                }
            } else {
                append(ch)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 4.dp),
    ) {
        MonoLabel(text, color = Palette.Faint, size = 7)
    }
}

@Composable
private fun Notice(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Palette.Wash)
            .padding(horizontal = 24.dp, vertical = 7.dp),
    ) {
        MonoLabel(text, color = Palette.Ink, size = 8)
    }
}

@Composable
private fun SuggestionRow(
    title: AnnotatedString,
    detail: String,
    onFill: () -> Unit,
    onCall: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable { onFill() }
            .padding(start = 24.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Palette.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MonoLabel(detail, color = Palette.Faint, size = 8)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(34.dp)
                .glassBlock(accent(0), 17.dp, 0.9f)
                .clickable(onClickLabel = "Call") { onCall() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Phone,
                contentDescription = "Call",
                tint = Palette.Ink,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun OutlinedAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .height(40.dp)
            .glassBlock(accent(2), 20.dp, 1.2f)
            .clickable { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Palette.Ink, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(7.dp))
        MonoLabel(label, color = Palette.Ink, size = 8)
    }
}

private val CallEntry.kind: String
    get() = when {
        missed -> "Missed"
        outgoing -> "Outgoing"
        else -> "Incoming"
    }
