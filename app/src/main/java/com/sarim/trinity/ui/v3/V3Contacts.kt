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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.ContactGroup
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.T9
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.PersonAvatar
import kotlinx.coroutines.launch

private enum class ContactFilter { All, Favorites, Work, Family, Blocked }

@Composable
fun V3ContactsScreen(
    state: TrinityState,
    onOpen: (Person) -> Unit,
    onNewContact: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(ContactFilter.All) }
    val groups = remember(state.contacts) { state.contactGroups() }
    val blockedNumbers = remember(state.blockStore.rules.value) { state.blockStore.rules.value.numbers }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val favorites = remember(state.contacts) { state.contacts.filter { it.starred }.take(12) }
    val blockedCount = remember(state.contacts, blockedNumbers) {
        state.contacts.count { person ->
            person.allNumbers.any { number -> blockedNumbers.any { rule -> BlockMatcher.sameNumber(rule.value, number.number) } }
        }
    }
    val filtered = remember(state.contacts, query, filter, groups, blockedNumbers) {
        val q = query.trim()
        state.contacts.filter { person ->
            val inFilter = when (filter) {
                ContactFilter.All -> true
                ContactFilter.Favorites -> person.starred
                ContactFilter.Work -> inGroup(person, groups, "work")
                ContactFilter.Family -> inGroup(person, groups, "family")
                ContactFilter.Blocked -> person.allNumbers.any { number ->
                    blockedNumbers.any { rule -> BlockMatcher.sameNumber(rule.value, number.number) }
                }
            }
            if (!inFilter) return@filter false
            if (q.isEmpty()) return@filter true
            person.name.contains(q, ignoreCase = true) ||
                person.allNumbers.any { it.number.contains(q, ignoreCase = true) } ||
                T9.rankContact(q, person) != null
        }.sortedWith(compareBy({ it.section.uppercase() }, { it.name.lowercase() }))
    }

    val letterIndex = remember(filtered) {
        val map = LinkedHashMap<String, Int>()
        filtered.forEachIndexed { index, person ->
            map.getOrPut(person.section.uppercase()) { index }
        }
        map
    }
    val letters = remember { ('A'..'Z').map { it.toString() } }
    val currentSection = filtered.getOrNull(listState.firstVisibleItemIndex)?.section?.uppercase()

    Column(Modifier.fillMaxSize()) {
        V3Header("Contacts", subtitle = state.contacts.size.toString() + " contacts")
        Box(Modifier.padding(horizontal = 20.dp)) {
            V3SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search contacts, groups, or T9...",
            )
        }
        if (favorites.isNotEmpty() && query.isBlank()) {
            Spacer(Modifier.height(16.dp))
            Mono(
                "FAVORITES",
                size = 10,
                spacing = 1.6f,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                favorites.forEach { person ->
                    FavoriteCard(
                        person = person,
                        label = favoriteLabel(person, groups),
                        onClick = { onOpen(person) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Mono(
                "GROUPS & LABELS",
                size = 10,
                spacing = 1.6f,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(8.dp))
        } else {
            Spacer(Modifier.height(12.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            V3Chip("All", filter == ContactFilter.All) { filter = ContactFilter.All }
            V3Chip(
                "Favorites" + if (favorites.isNotEmpty()) " (" + favorites.size + ")" else "",
                filter == ContactFilter.Favorites,
                dot = if (filter == ContactFilter.Favorites) V3.Amber else null,
            ) { filter = ContactFilter.Favorites }
            if (groups.any { it.name.equals("Work", true) } || filter == ContactFilter.Work) {
                V3Chip("Work (" + state.contacts.count { inGroup(it, groups, "work") } + ")", filter == ContactFilter.Work) { filter = ContactFilter.Work }
            }
            if (groups.any { it.name.equals("Family", true) } || filter == ContactFilter.Family) {
                V3Chip("Family (" + state.contacts.count { inGroup(it, groups, "family") } + ")", filter == ContactFilter.Family) { filter = ContactFilter.Family }
            }
            V3Chip(
                "Blocked List" + if (blockedCount > 0) " (" + blockedCount + ")" else "",
                filter == ContactFilter.Blocked,
                dot = if (filter == ContactFilter.Blocked) V3.Red else null,
            ) { filter = ContactFilter.Blocked }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Mono(filtered.size.toString() + " CONTACTS", size = 10, spacing = 1.4f)
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f).height(1.dp).background(V3.LineSoft))
            if (currentSection != null) {
                Spacer(Modifier.width(12.dp))
                Mono(currentSection, size = 10, spacing = 1.4f, color = V3.Ink)
            }
        }
        Box(Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 34.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                var lastSection = ""
                filtered.forEachIndexed { index, person ->
                    val section = person.section.uppercase()
                    if (section != lastSection) {
                        lastSection = section
                        item(key = "section-" + section + "-" + index) {
                            Row(
                                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Mono(section, size = 10, spacing = 1.6f, color = V3.Muted)
                                Spacer(Modifier.width(10.dp))
                                Box(Modifier.weight(1f).height(1.dp).background(V3.LineSoft))
                            }
                        }
                    }
                    item(key = person.id) {
                        ContactRow(person = person, onOpen = { onOpen(person) }, onCall = {
                            state.call(person.number, person.name)
                        })
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 58.dp, top = 2.dp)
                                .height(1.dp)
                                .background(V3.LineSoft),
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item { EmptyContacts(filter) }
                }
            }

            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .fillMaxHeight(0.82f),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                letters.forEach { letter ->
                    val enabled = letterIndex.containsKey(letter)
                    Text(
                        letter,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (letter == currentSection) V3.Green else if (enabled) V3.Muted else V3.Line,
                        modifier = Modifier
                            .width(18.dp)
                            .clickable(enabled = enabled) {
                                letterIndex[letter]?.let { index -> scope.launch { listState.scrollToItem(index) } }
                            }
                            .padding(vertical = 1.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Box(Modifier.align(Alignment.BottomEnd)) {
                V3Fab(Icons.Outlined.PersonAddAlt, "New contact", onNewContact)
            }
        }
    }
}

@Composable
private fun FavoriteCard(person: Person, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .width(116.dp)
            .shadow(2.dp, shape, clip = false)
            .clip(shape)
            .background(V3.Surface)
            .border(1.dp, V3.Line, shape)
            .clickable { onClick() }
            .padding(top = 14.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            PersonAvatar(person.initials, person.photoUri, size = 54)
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(V3.Surface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Star, contentDescription = null, tint = V3.Ink, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            person.name,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = V3.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        if (label.isNotBlank()) {
            Text(
                label,
                fontSize = 10.5.sp,
                color = V3.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

private fun favoriteLabel(person: Person, groups: List<ContactGroup>): String {
    val ids = person.groupIds.toSet()
    return groups.firstOrNull { it.id in ids }?.name.orEmpty()
}

@Composable
private fun ContactRow(person: Person, onOpen: () -> Unit, onCall: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .padding(horizontal = 2.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PersonAvatar(person.initials, person.photoUri, size = 44)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    person.name,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = V3.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (person.starred) {
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Outlined.Star, contentDescription = null, tint = V3.Muted, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                person.number,
                fontSize = 12.5.sp,
                color = V3.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.size(36.dp).clip(CircleShape).clickable { onCall() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Phone, contentDescription = "Call", tint = V3.Muted, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun EmptyContacts(filter: ContactFilter) {
    Column(
        Modifier.fillMaxWidth().padding(top = 70.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = V3.Faint, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            if (filter == ContactFilter.Blocked) "No blocked contacts" else "No contacts here",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = V3.Ink,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (filter == ContactFilter.Blocked) "Numbers you block in Trinity Shield are matched here." else "Save someone from a call or a message.",
            fontSize = 13.sp,
            color = V3.Muted,
            textAlign = TextAlign.Center,
        )
    }
}

private fun inGroup(person: Person, groups: List<ContactGroup>, name: String): Boolean {
    val ids = groups.filter { it.name.equals(name, ignoreCase = true) }.map { it.id }.toSet()
    return person.groupIds.any { it in ids }
}
