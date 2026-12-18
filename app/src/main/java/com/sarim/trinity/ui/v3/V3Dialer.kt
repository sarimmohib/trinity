package com.sarim.trinity.ui.v3

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Backspace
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.T9
import com.sarim.trinity.data.T9Match
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.formatNumber
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val dialKeys = listOf(
    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
    listOf("*" to "", "0" to "+", "#" to ""),
)

/**
 * The Dialer tab. T9 matches are offered as optional suggestions, but they
 * never replace what was typed: CALL uses the field's exact contents, and only
 * an explicit tap on a suggestion calls a contact. If a contact matched on one
 * of its numbers, the suggestion shows and calls that number. USSD/MMI service
 * codes (*747#, *#06#, ...) therefore reach the call path as entered.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun V3DialerScreen(
    state: TrinityState,
    onNewContact: (String) -> Unit,
    onNewMessage: (String) -> Unit,
) {
    LaunchedEffect(Unit) { state.refreshIfStale() }
    val number = state.dialpadNumber
    // Where the next dial key inserts and what the delete key removes. Tapping
    // the number places it at that character boundary, so a digit in the middle
    // can be removed or replaced without retyping everything after it.
    var cursor by remember { mutableStateOf(number.length) }
    // The cursor is clamped synchronously by commit() after every edit. A former
    // effect keyed on `number` also clamped it after composition; with fast input
    // it could run against an older number and pull the caret back a character,
    // which made the next key land in the wrong place.
    val safeCursor = cursor.coerceIn(0, number.length)
    val numberScroll = rememberScrollState()
    var numberViewport by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    // Keep digit cells tied to the font scale so adjusted text never overlaps.
    val digitSlot = with(density) { 14.sp.toDp() + 5.dp }
    val digitSlotPx = with(density) { digitSlot.toPx() }
    val rules by state.blockStore.rules.collectAsState()
    val blocked = BlockMatcher.match(null, number, null, rules)

    // T9 suggestions are optional actions and never feed CALL. Contact rows are
    // deliberately not capped so every match for the typed digits is shown;
    // a long list scrolls inside the suggestion area. Service-code input is
    // not T9-searched at all. Tapping a row uses the number that matched, not
    // necessarily the contact's primary number.
    val suggestionQuery = dialSuggestionQuery(number)
    val contactMatches = remember(number, state.contacts) {
        dialContactSuggestions(number, state.contacts)
    }
    val recentMatches = remember(suggestionQuery, state.calls) {
        if (suggestionQuery == null) emptyList()
        else {
            val seen = HashSet<String>()
            T9.filterCalls(suggestionQuery, state.calls)
                .filter { (entry, _) ->
                    val key = entry.number.filter { it.isDigit() }.ifEmpty { entry.number }
                    seen.add(key)
                }
                .take(3)
        }
    }
    val showMatches = contactMatches.isNotEmpty() || recentMatches.isNotEmpty()
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    // Keep the caret (and the digits just typed) inside the visible field. The
    // scroll amount is changed only here; it never touches the caret itself.
    LaunchedEffect(number.length, safeCursor, numberViewport, digitSlotPx) {
        if (numberViewport <= 0) return@LaunchedEffect
        val maxScroll = (digitSlotPx * (number.length + 1) - numberViewport).coerceAtLeast(0f)
        val caretStart = digitSlotPx * safeCursor
        val caretEnd = caretStart + with(density) { 2.dp.toPx() }
        val current = numberScroll.value.toFloat()
        val wanted = when {
            caretStart < current -> caretStart
            caretEnd > current + numberViewport -> caretEnd - numberViewport
            else -> current
        }
        val target = wanted.coerceIn(0f, maxScroll).roundToInt()
        if (target != numberScroll.value) numberScroll.scrollTo(target)
    }

    // CALL always uses the field's exact contents. Suggestion rows are separate
    // clickable targets; nothing resolves or replaces the typed number.
    val canCall = number.isNotBlank()
    val fieldHint = when {
        number.isEmpty() -> "DIAL A NUMBER OR CODE"
        number.any { it == '*' || it == '#' } -> "SERVICE CODE"
        showMatches -> "CALL DIALS AS TYPED"
        else -> ""
    }

    fun commit(next: String, nextCursor: Int) {
        state.typeDigits(next)
        cursor = nextCursor.coerceIn(0, next.length)
    }

    fun insert(text: String) {
        val (next, at) = dialInsert(state.dialpadNumber, cursor, text)
        commit(next, at)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun backspace() {
        val (next, at) = dialBackspace(state.dialpadNumber, cursor)
        commit(next, at)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrinityMark(Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "TRINITY",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                color = V3.Ink,
            )
        }

        // Suggestions and notices share the area above the number field. The
        // field and keypad stay fixed; a long suggestion list scrolls here rather
        // than pushing them off screen.
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            val showBlocked = blocked != null
            if (showMatches || showBlocked || copied || !state.canPlaceCalls()) {
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    if (showMatches) {
                        MatchCard(title = "SUGGESTIONS · OPTIONAL") {
                            if (contactMatches.isNotEmpty()) {
                                contactMatches.forEachIndexed { index, (person, _) ->
                                    // A suggestion acts only when tapped, and acts
                                    // on the number that actually matched the typed
                                    // digits rather than assuming the primary one.
                                    val suggestionNumber = dialSuggestionNumber(number, person)
                                    DialContactRow(
                                        initials = person.initials,
                                        photoUri = person.photoUri,
                                        title = person.name,
                                        detail = formatNumber(suggestionNumber),
                                        starred = person.starred,
                                        onCall = { state.call(suggestionNumber, person.name) },
                                        onMessage = { onNewMessage(suggestionNumber) },
                                    )
                                    if (index != contactMatches.lastIndex) RowRule()
                                }
                            } else {
                                recentMatches.forEachIndexed { index, (entry, _) ->
                                    DialContactRow(
                                        initials = entry.initials,
                                        photoUri = null,
                                        title = entry.displayName,
                                        detail = formatNumber(entry.number),
                                        starred = false,
                                        onCall = { state.call(entry.number, entry.name) },
                                        onMessage = { onNewMessage(entry.number) },
                                    )
                                    if (index != recentMatches.lastIndex) RowRule()
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (showBlocked && blocked != null) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(V3.RedWash)
                                .clickable { state.removeNumber(blocked.value) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = V3.Red, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Blocked by rules",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = V3.Red,
                                modifier = Modifier.weight(1f),
                            )
                            Mono("UNBLOCK", color = V3.Red, size = 8, spacing = 1.1f)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (!state.canPlaceCalls()) {
                        NoticeLine("No telephony on this device · a call cannot connect")
                        Spacer(Modifier.height(6.dp))
                    }
                    if (copied) {
                        NoticeLine("Copied number")
                    }
                }
            }
        }

        // The digits and the fixed keypad never depend on what the notice area is
        // showing.
        val fieldShape = RoundedCornerShape(18.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .shadow(1.5.dp, fieldShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.08f))
                .clip(fieldShape)
                .background(V3.Surface)
                .border(1.dp, V3.Line, fieldShape)
                .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .pointerInput(digitSlot) {
                            detectTapGestures(
                                onTap = { offset ->
                                    // Snap to the nearest character boundary. The tap
                                    // is in viewport coordinates, so include the scrolled
                                    // offset; the rest of the field maps to the number end.
                                    val slot = digitSlot.toPx()
                                    cursor = ((numberScroll.value + offset.x) / slot).roundToInt()
                                        .coerceIn(0, state.dialpadNumber.length)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onLongPress = {
                                    val current = state.dialpadNumber
                                    if (current.isNotEmpty()) {
                                        clipboard.setText(AnnotatedString(current))
                                        copied = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                            )
                        },
                    verticalArrangement = Arrangement.Center,
                ) {
                    // The number scrolls horizontally once it outgrows the field.
                    // Content includes one extra slot so the caret after the last
                    // digit can always be scrolled fully into view.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .clipToBounds()
                            .onSizeChanged { numberViewport = it.width },
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .horizontalScroll(numberScroll),
                        ) {
                            Box(
                                Modifier
                                    .width(digitSlot * (number.length + 1))
                                    .height(30.dp),
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxHeight()
                                        .height(30.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    number.forEach { ch ->
                                        Box(
                                            Modifier.width(digitSlot).fillMaxHeight(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                ch.toString(),
                                                color = V3.Ink,
                                                fontSize = 25.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                                if (number.isNotEmpty()) {
                                    Box(
                                        Modifier
                                            .align(Alignment.CenterStart)
                                            .offset(x = digitSlot * safeCursor)
                                            .width(2.dp)
                                            .height(26.dp)
                                            .background(V3.Green),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        fieldHint,
                        color = V3.Muted,
                        fontSize = 10.sp,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(V3.LineSoft),
                )
                Box(
                    Modifier
                        .size(44.dp)
                        .combinedClickable(
                            onClick = { backspace() },
                            onLongClick = { commit("", 0) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Backspace,
                        contentDescription = "Delete digit before cursor",
                        tint = if (number.isEmpty()) V3.Faint else V3.Ink,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Box(
                    Modifier
                        .size(44.dp)
                        .clickable(enabled = number.isNotBlank()) {
                            if (number.isNotBlank()) onNewContact(number)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.PersonAdd,
                        contentDescription = "Save as new contact",
                        tint = if (number.isBlank()) V3.Faint else V3.Ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            dialKeys.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(55.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    row.forEach { (digit, letters) ->
                        DialKey(
                            digit = digit,
                            letters = letters,
                            onTap = { insert(digit) },
                            onLong = if (digit == "0") ({ insert("+") }) else null,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(9.dp))

        if (state.simCards.size >= 2) {
            val chosen = state.selectedSubscription ?: state.defaultSubscription
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, V3.Line, RoundedCornerShape(16.dp))
                    .padding(2.dp),
            ) {
                state.simCards.forEach { card ->
                    val active = chosen == card.subscriptionId
                    val text = buildString {
                        append(card.tag.uppercase())
                        card.carrier?.takeIf { it.isNotBlank() }?.let { append(" · "); append(it) }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) V3.Green else Color.Transparent)
                            .clickable { state.selectSim(if (active) null else card.subscriptionId) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text,
                            color = if (active) Color.White else V3.Muted,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
        }

        val buttonShape = RoundedCornerShape(27.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 10.dp)
                .height(54.dp)
                .shadow(
                    7.dp,
                    buttonShape,
                    clip = false,
                    ambientColor = if (canCall) V3.Green.copy(alpha = 0.30f) else Color.Transparent,
                    spotColor = if (canCall) V3.Green.copy(alpha = 0.32f) else Color.Transparent,
                )
                .clip(buttonShape)
                .background(if (canCall) V3.Green else V3.Line)
                // CALL dials the typed field only. Suggestions above are separate,
                // explicit actions and must never be resolved into this path.
                .clickable(enabled = canCall) {
                    if (canCall) state.call(number, null)
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.Phone,
                contentDescription = null,
                tint = if (canCall) Color.White else V3.Faint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                if (number.isEmpty()) "CALL" else "CALL · " + formatNumber(number),
                color = if (canCall) Color.White else V3.Faint,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun androidx.compose.foundation.layout.RowScope.DialKey(digit: String, letters: String, onTap: () -> Unit, onLong: (() -> Unit)?) {
    val shape = RoundedCornerShape(16.dp)
    val haptic = LocalHapticFeedback.current
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .shadow(1.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.10f))
            .clip(shape)
            .background(V3.Surface)
            .border(1.dp, V3.Line, shape)
            .combinedClickable(
                onClick = onTap,
                onLongClick = {
                    if (onLong != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLong()
                    }
                },
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            digit,
            color = V3.Ink,
            fontSize = 25.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (letters.isNotEmpty()) {
            Text(
                letters,
                color = V3.Muted,
                fontSize = 9.sp,
                letterSpacing = 0.8.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun MatchCard(title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(2.5.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.10f))
            .clip(shape)
            .background(V3.Surface)
            .border(1.dp, V3.Line, shape),
    ) {
        Mono(
            title,
            color = V3.Muted,
            size = 10,
            spacing = 1.5f,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp),
        )
        content()
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun DialContactRow(
    initials: String,
    photoUri: String?,
    title: String,
    detail: String,
    starred: Boolean,
    onCall: () -> Unit,
    onMessage: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Call $title") { onCall() }
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V3Avatar(initials, photoUri, size = 39)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = V3.Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                detail,
                color = V3.Muted,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (starred) {
            Icon(Icons.Filled.Star, contentDescription = "Favourite", tint = V3.Muted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(2.dp))
        }
        Box(Modifier.size(34.dp).clip(CircleShape).clickable { onCall() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Phone, contentDescription = "Call " + title, tint = V3.Ink, modifier = Modifier.size(18.dp))
        }
        Box(Modifier.size(34.dp).clip(CircleShape).clickable { onMessage() }, contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = "Message " + title, tint = V3.Ink, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun RowRule() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 67.dp, end = 14.dp)
            .height(1.dp)
            .background(V3.LineSoft),
    )
}

@Composable
private fun NoticeLine(text: String) {
    Text(
        text,
        color = V3.Muted,
        fontSize = 11.5.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    )
}

/**
 * Inserts dial characters at the caret and returns the new number and caret
 * position. Anything that is not dialable is ignored, mirroring the state
 * filter, so a paste-like call cannot leave the caret pointing past the text.
 */
internal fun dialInsert(current: String, cursor: Int, text: String): Pair<String, Int> {
    val safe = text.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
    val at = cursor.coerceIn(0, current.length)
    if (safe.isEmpty()) return current to at
    return (current.substring(0, at) + safe + current.substring(at)) to (at + safe.length)
}

/** Removes the character before the caret. A caret at the start deletes nothing. */
internal fun dialBackspace(current: String, cursor: Int): Pair<String, Int> {
    val at = cursor.coerceIn(0, current.length)
    if (at == 0) return current to 0
    return current.removeRange(at - 1, at) to (at - 1)
}

/**
 * The query used to look up dialer suggestions, or null when the field holds a
 * service code or another entry that should not be T9-searched. A leading plus
 * is allowed so international numbers still surface contacts. This only gates
 * the suggestion list; CALL always uses the unmodified field contents.
 */
internal fun dialSuggestionQuery(number: String): String? {
    val body = if (number.startsWith("+")) number.substring(1) else number
    return number.takeIf { body.isNotEmpty() && body.all { ch -> ch in '0'..'9' } }
}

/** All contact matches for the current dialer input, without a display cap. */
internal fun dialContactSuggestions(number: String, contacts: List<Person>): List<Pair<Person, T9Match>> {
    val query = dialSuggestionQuery(number) ?: return emptyList()
    return T9.filterContacts(query, contacts)
}

/**
 * Picks the number a dialer suggestion should show and dial. When the typed
 * digits match a stored number, the best matching number wins, so tapping a row
 * calls the number the user is looking at. Otherwise the contact's primary
 * number is used. This is only for the suggestion's explicit action — CALL
 * still dials the field itself and never consults this.
 */
internal fun dialSuggestionNumber(query: String, person: Person): String {
    val primary = person.number
    var best = primary
    var bestScore = T9.matchNumber(query, primary)
    for (entry in person.allNumbers) {
        val score = T9.matchNumber(query, entry.number)
        if (score > bestScore) {
            bestScore = score
            best = entry.number
        }
    }
    return best
}
