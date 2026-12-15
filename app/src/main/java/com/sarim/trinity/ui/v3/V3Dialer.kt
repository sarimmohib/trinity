package com.sarim.trinity.ui.v3

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.T9
import com.sarim.trinity.data.T9Match
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.PersonAvatar

private val keys = listOf(
    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
    listOf("*" to "", "0" to "+", "#" to ""),
)

@Composable
fun V3DialerScreen(
    state: TrinityState,
    onNewContact: (String) -> Unit,
) {
    val number = state.dialpadNumber
    val digits = number.filter { it.isDigit() }
    val matches = remember(digits, state.contacts) {
        if (digits.isBlank()) emptyList() else T9.filterContacts(digits, state.contacts).take(3)
    }
    val quick = remember(state.contacts, state.calls, digits) {
        if (digits.isNotBlank()) emptyList()
        else {
            val starred = state.contacts.filter { it.starred }
            val recentPeople = state.calls.mapNotNull { call ->
                state.contacts.firstOrNull { contact ->
                    contact.number == call.number || (call.name != null && contact.name == call.name)
                }
            }
            (starred + recentPeople).distinctBy { it.id }.take(3)
        }
    }
    val shown: List<Pair<Person, T9Match?>> = if (digits.isBlank()) {
        quick.map { it to null }
    } else {
        matches.map { it.first to it.second }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrinityMark(Modifier.size(28.dp))
            Spacer(Modifier.width(11.dp))
            Text(
                "TRINITY",
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.4.sp,
                color = V3.Ink,
            )
        }

        Spacer(Modifier.height(80.dp))

        if (digits.isBlank() || shown.isNotEmpty() || number.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 184.dp)
                    .shadow(2.dp, RoundedCornerShape(18.dp), clip = false)
                    .clip(RoundedCornerShape(18.dp))
                    .background(V3.Surface)
                    .border(1.dp, V3.Line, RoundedCornerShape(18.dp)),
            ) {
                Mono(
                    if (digits.isBlank()) "FAVORITES" else "T9 MATCHES",
                    size = 10,
                    spacing = 1.6f,
                    modifier = Modifier.padding(start = 16.dp, top = 13.dp, bottom = 3.dp),
                )
                if (shown.isEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            if (digits.isBlank()) "No favorites yet" else "No matching contacts",
                            fontSize = 14.sp,
                            color = V3.Muted,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (digits.isBlank()) "Star a contact to keep them one tap away." else "Keep typing, or call the number as dialled.",
                            fontSize = 11.5.sp,
                            color = V3.Faint,
                        )
                    }
                }
                shown.forEachIndexed { index, pair ->
                    MatchRow(
                        person = pair.first,
                        letters = pair.second?.nameMatchIndices ?: emptySet(),
                        onCall = { state.call(pair.first.number, pair.first.name) },
                        onMessage = {
                            val conversation = state.conversations.firstOrNull {
                                it.address == pair.first.number || it.name == pair.first.name
                            }
                            if (conversation != null) state.openThread(conversation)
                        },
                    )
                    if (index < shown.lastIndex) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 66.dp)
                                .height(1.dp)
                                .background(V3.LineSoft),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            Spacer(Modifier.height(12.dp))
        }

        Row(
            Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(V3.Surface)
                .border(1.dp, V3.Line, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (number.isEmpty()) "Enter a number" else number,
                    fontSize = if (number.isEmpty()) 21.sp else 34.sp,
                    fontWeight = if (number.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                    letterSpacing = if (number.isEmpty()) 0.sp else 2.2.sp,
                    color = if (number.isEmpty()) V3.Faint else V3.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (number.isNotEmpty()) {
                    Text(
                        letterHint(matches).ifBlank { " " },
                        fontFamily = V3.Mono,
                        fontSize = 10.sp,
                        color = V3.Muted,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                    )
                }
            }
            if (number.isNotEmpty()) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { state.typeDigits(number.dropLast(1)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Backspace, contentDescription = "Delete", tint = V3.Ink, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(2.dp))
            }
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable { onNewContact(number) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.PersonAddAlt, contentDescription = "Add contact", tint = V3.Ink, modifier = Modifier.size(22.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val gap = 8.dp
            val tileHeight = ((maxHeight - gap * 3) / 4).coerceIn(48.dp, 78.dp)
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    keys.forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().height(tileHeight),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { (digit, letters) ->
                                Key(
                                    digit = digit,
                                    letters = letters,
                                    modifier = Modifier.weight(1f).fillMaxSize(),
                                    onClick = { state.typeDigits(number + digit) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.simCards.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(V3.Surface)
                    .border(1.dp, V3.Line, RoundedCornerShape(20.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                state.simCards.forEach { card ->
                    val selected = card.subscriptionId == state.selectedSubscription
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(17.dp))
                            .background(if (selected) V3.Green else Color.Transparent)
                            .clickable { state.selectSim(card.subscriptionId) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            card.tag + " \u00B7 " + (card.carrier ?: card.label),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) Color.White else V3.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        val canCall = number.isNotBlank() && state.canPlaceCalls()
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(if (canCall) V3.Green else V3.Green.copy(alpha = 0.34f))
                .clickable(enabled = canCall) { state.call(number) }
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Outlined.Phone, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
            Text(
                if (number.isBlank()) "CALL" else "CALL \u00B7 " + number,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Key(
    digit: String,
    letters: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .shadow(1.dp, shape, clip = false)
            .clip(shape)
            .background(V3.Surface)
            .border(1.dp, V3.LineSoft, shape)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(digit, fontSize = 25.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink, lineHeight = 28.sp)
        if (letters.isNotEmpty()) {
            Text(letters, fontSize = 9.sp, letterSpacing = 1.1.sp, color = V3.Muted)
        }
    }
}

@Composable
private fun MatchRow(
    person: Person,
    letters: Set<Int>,
    onCall: () -> Unit,
    onMessage: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonAvatar(person.initials, person.photoUri, size = 40)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    person.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = V3.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (person.starred) {
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Outlined.Star, contentDescription = "Favorite", tint = V3.Muted, modifier = Modifier.size(14.dp))
                }
            }
            Text(
                person.number,
                fontSize = 12.5.sp,
                color = V3.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.size(38.dp).clip(CircleShape).clickable { onCall() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Phone, contentDescription = "Call", tint = V3.Muted, modifier = Modifier.size(19.dp))
        }
        Box(
            Modifier.size(38.dp).clip(CircleShape).clickable { onMessage() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = "Message", tint = V3.Muted, modifier = Modifier.size(19.dp))
        }
    }
}

/** The letters the top matches actually selected, as J-A-M / K-A-M. */
private fun letterHint(matches: List<Pair<Person, T9Match>>): String {
    val words = matches.mapNotNull { (person, match) ->
        val indices = match.nameMatchIndices
        if (indices.isEmpty()) return@mapNotNull null
        indices.sorted().mapNotNull { person.name.getOrNull(it) }.joinToString("-").uppercase()
    }.distinct()
    return words.take(2).joinToString(" / ")
}
