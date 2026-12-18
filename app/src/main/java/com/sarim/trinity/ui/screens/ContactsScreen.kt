package com.sarim.trinity.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.ContactDuplicates
import com.sarim.trinity.data.ContactGroup
import com.sarim.trinity.data.Person
import com.sarim.trinity.data.T9
import com.sarim.trinity.ui.TrinityState
import com.sarim.trinity.ui.components.BottomAction
import com.sarim.trinity.ui.components.EmptyNote
import com.sarim.trinity.ui.components.Hairline
import com.sarim.trinity.ui.components.InkSheet
import com.sarim.trinity.ui.components.MonoLabel
import com.sarim.trinity.ui.components.PersonAvatar
import com.sarim.trinity.ui.components.Selection
import com.sarim.trinity.ui.components.SelectionAction
import com.sarim.trinity.ui.components.SelectionBar
import com.sarim.trinity.ui.components.SelectionMark
import com.sarim.trinity.ui.components.SheetAction
import com.sarim.trinity.ui.components.glassBlock
import com.sarim.trinity.ui.components.uiLabel
import com.sarim.trinity.ui.formatNumber
import com.sarim.trinity.ui.theme.Palette
import com.sarim.trinity.ui.v3.V3
import com.sarim.trinity.ui.v3.V3Avatar
import com.sarim.trinity.ui.v3.V3Chip
import com.sarim.trinity.ui.v3.V3Fab
import com.sarim.trinity.ui.v3.V3Header
import com.sarim.trinity.ui.v3.V3SearchField
import com.sarim.trinity.ui.v3.V3SectionLabel
import kotlinx.coroutines.launch

private sealed interface ContactFilter {
    data object All : ContactFilter
    data object Favorites : ContactFilter
    data class Group(val id: Long, val name: String) : ContactFilter
    data object Blocked : ContactFilter
}

private fun personMatches(person: Person, needle: String, digits: String): Boolean =
    when {
        needle.isBlank() -> true
        person.name.contains(needle, ignoreCase = true) -> true
        digits.isNotEmpty() && person.allNumbers.any {
            it.number.filter { c -> c.isDigit() }.contains(digits)
        } -> true
        person.emails.any { it.contains(needle, ignoreCase = true) } -> true
        T9.isT9NameQuery(needle) && T9.matchName(needle, person.name) != null -> true
        else -> false
    }

private fun Person.primaryLabel(): String =
    allNumbers.firstOrNull()?.label?.trim()?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty()

private fun Person.canText(): Boolean =
    allNumbers.any {
        val label = it.label.uppercase()
        "MOBILE" in label || "CELL" in label
    }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsScreen(
    state: TrinityState,
    onOpenPerson: (Person) -> Unit,
    onSearch: () -> Unit,
    onNewContact: () -> Unit,
    onSettings: () -> Unit,
    onCall: (Person) -> Unit = {},
    onMessage: (Person) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val rules by state.blockStore.rules.collectAsState()
    val selection = remember { Selection<Person> { it.id } }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    // M6: groups are read-only. Membership is already on each Person, so the
    // filter is an in-memory check — Trinity never edits groups across accounts.
    val groups = state.contactGroups()
    var filter by remember { mutableStateOf<ContactFilter>(ContactFilter.All) }
    var showDuplicates by remember { mutableStateOf(false) }
    var showTools by remember { mutableStateOf(false) }

    // A contact added anywhere else must be here when the tab comes back.
    LaunchedEffect(Unit) { state.refreshIfStale() }

    // Matched once per contact list and rule set, instead of for the whole book on
    // every recomposition and again for each row as it scrolls into view.
    val blockedIds = remember(state.contacts, rules) {
        state.contacts
            .filter { BlockMatcher.match(it.name, it.number, null, rules) != null }
            .mapTo(HashSet()) { it.id }
    }
    val blockedCount = blockedIds.size
    val needle = query.trim()
    // Group membership is read from the contact snapshot, so filtering never
    // touches the provider. All is the unrestricted chip.
    val filtered = remember(state.contacts, filter, blockedIds, query) {
        val digits = query.filter { it.isDigit() }
        val base = when (val chosen = filter) {
            ContactFilter.All -> state.contacts
            ContactFilter.Favorites -> state.contacts.filter { it.starred }
            ContactFilter.Blocked -> state.contacts.filter { it.id in blockedIds }
            is ContactFilter.Group -> state.contacts.filter { chosen.id in it.groupIds }
        }
        base.filter { personMatches(it, needle, digits) }
    }
    val sections = remember(filtered) { filtered.groupBy { it.section }.toSortedMap() }
    // Starred contacts are pinned above the alphabetical book. They stay in the
    // book too, so the same person appears once in each part of the list.
    val favourites = remember(filtered) { filtered.filter { it.starred } }
    val picked = if (selection.active) filtered.filter { selection.contains(it) } else emptyList()

    // Back drops the selection before it leaves the tab.
    androidx.activity.compose.BackHandler(enabled = selection.active) { selection.clear() }

    Column(Modifier.fillMaxSize()) {
        V3Header(title = "Contacts", subtitle = "${state.contacts.size} contacts")
        V3SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search contacts, groups, or T9...",
            modifier = Modifier.padding(horizontal = 20.dp),
            trailing = {
                Icon(
                    Icons.Outlined.Tune,
                    contentDescription = "Contact tools and filters",
                    tint = Palette.Muted,
                    modifier = Modifier
                        .size(23.dp)
                        .clickable { showTools = true },
                )
            },
        )

        Box(Modifier.weight(1f)) {
            when {
                state.contacts.isEmpty() -> EmptyNote("No contacts yet.")

                filtered.isEmpty() -> EmptyNote(
                    when {
                        needle.isNotBlank() -> "No contacts match \"$needle\"."
                        filter == ContactFilter.Favorites -> "No favourite contacts yet."
                        filter == ContactFilter.Blocked -> "No blocked contacts."
                        filter is ContactFilter.Group -> "No contacts in this group."
                        else -> "No contacts yet."
                    },
                )

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            top = 4.dp,
                            bottom = if (selection.active) 128.dp else 96.dp,
                        ),
                    ) {
                        if (favourites.isNotEmpty()) {
                            item(key = "header-favourites", contentType = "header") {
                                V3SectionLabel(
                                    "FAVORITES",
                                    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 10.dp),
                                )
                            }
                            item(key = "favourites") {
                                FavouritesCarousel(
                                    favourites = favourites,
                                    blockedIds = blockedIds,
                                    selection = selection,
                                    onOpenPerson = onOpenPerson,
                                )
                            }
                        }
                        item(key = "header-groups", contentType = "header") {
                            V3SectionLabel(
                                "GROUPS & LABELS",
                                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 10.dp),
                            )
                        }
                        item(key = "group-chips") {
                            ContactFiltersRow(
                                groups = groups,
                                contacts = state.contacts,
                                blockedCount = blockedCount,
                                filter = filter,
                                onFilter = { filter = it },
                            )
                        }
                        item(key = "header-contact-list", contentType = "header") {
                            V3SectionLabel(
                                "CONTACT LIST",
                                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 6.dp),
                            )
                        }
                        sections.forEach { (letter, people) ->
                            stickyHeader(key = "header-$letter", contentType = "header") {
                                SectionHeader(letter, people.size)
                            }
                            items(people, key = { it.id }, contentType = { "person" }) { person ->
                                val blocked = person.id in blockedIds
                                PersonRow(
                                    person = person,
                                    blocked = blocked,
                                    selecting = selection.active,
                                    selected = selection.contains(person),
                                    onClick = {
                                        if (selection.active) selection.toggle(person)
                                        else onOpenPerson(person)
                                    },
                                    onLongPress = { selection.start(person) },
                                    onCall = { onCall(person) },
                                    onMessage = { onMessage(person) },
                                )
                            }
                        }
                        item {
                            Spacer(Modifier.height(16.dp))
                        }
                    }

                    // Alphabet index: the whole A–Z rail of the mockup, with the
                    // letters that actually have contacts acting as thumb-reachable
                    // jumps and the rest staying quietly inert.
                    if (sections.isNotEmpty()) {
                        val starts = LinkedHashMap<Char, Int>()
                        // Favourites header + carousel, groups header + chips, and
                        // the contact list label come before the first letter.
                        var running = (if (favourites.isEmpty()) 0 else 2) + 3
                        sections.forEach { (letter, people) ->
                            starts[letter] = running
                            running += 1 + people.size
                        }
                        val railLetters = remember(sections) {
                            ('A'..'Z').toList() + if ('#' in sections) listOf('#') else emptyList()
                        }
                        Column(
                            Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(end = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            railLetters.forEach { letter ->
                                val target = starts[letter]
                                Text(
                                    letter.toString(),
                                    fontSize = 10.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = if (target != null) FontWeight.Medium else FontWeight.Normal,
                                    color = if (target != null) V3.Ink else Palette.Line,
                                    modifier = if (target != null) {
                                        Modifier
                                            .clickable(onClickLabel = "Jump to section $letter") {
                                                scope.launch { listState.scrollToItem(target) }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    } else {
                                        Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Floating glass action over the list, no solid strip behind it. Picked
            // contacts get the selection bar in the same place.
            if (selection.active) {
                SelectionBar(
                    count = picked.size,
                    actions = buildList {
                        if (picked.size == 1) {
                            add(SelectionAction("Open") { onOpenPerson(picked.first()) })
                        }
                        add(
                            SelectionAction("Copy") {
                                val numbers = picked.flatMap { person ->
                                    person.allNumbers.map { it.number }
                                }
                                clipboard.setText(AnnotatedString(numbers.joinToString("\n")))
                                selection.clear()
                            },
                        )
                        add(
                            SelectionAction("Block") {
                                picked.forEach { person ->
                                    person.allNumbers.forEach { state.addRule(it.number) }
                                }
                                selection.clear()
                            },
                        )
                        add(SelectionAction("Delete") { confirmBulkDelete = true })
                        if (picked.size < filtered.size) {
                            add(SelectionAction("All") { selection.pickAll(filtered) })
                        }
                    },
                    onClear = { selection.clear() },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            } else {
                Box(Modifier.align(Alignment.BottomEnd)) {
                    V3Fab(
                        icon = Icons.Outlined.Add,
                        contentDescription = "New contact",
                        onClick = onNewContact,
                    )
                }
            }
        }
    }

    if (confirmBulkDelete && picked.isNotEmpty()) {
        val doomed = picked
        InkSheet(
            title = if (doomed.size == 1) "DELETE CONTACT" else "DELETE ${doomed.size} CONTACTS",
            actions = listOf(
                SheetAction("Delete from contacts", "CANNOT BE UNDONE") {
                    confirmBulkDelete = false
                    state.deleteContacts(doomed) { selection.clear() }
                },
                SheetAction("Keep them") { },
            ),
            onDismiss = { confirmBulkDelete = false },
        )
    }

    if (showTools) {
        val pairCount = ContactDuplicates.candidates(state.contacts).size
        InkSheet(
            title = "CONTACT TOOLS",
            actions = listOf(
                SheetAction("Search all of Trinity", "CALLS · TEXTS · CONTACTS") {
                    showTools = false
                    onSearch()
                },
                SheetAction(
                    "Find duplicate contacts",
                    if (pairCount == 1) "1 POSSIBLE PAIR" else "$pairCount POSSIBLE PAIRS",
                ) {
                    showTools = false
                    showDuplicates = true
                },
                SheetAction("Clear search and filters") {
                    query = ""
                    filter = ContactFilter.All
                    showTools = false
                },
                SheetAction("Close") { showTools = false },
            ),
            onDismiss = { showTools = false },
        )
    }

    if (showDuplicates) {
        val pairs = ContactDuplicates.candidates(state.contacts).take(20)
        InkSheet(
            title = "DUPLICATE CONTACTS",
            actions = pairs.flatMap { (a, b) ->
                val hint = if (ContactDuplicates.isStrong(a, b)) "SAME NUMBER" else "SAME NAME"
                listOf(
                    SheetAction("Keep ${a.name} · merge ${b.name}", hint) {
                        state.mergeContacts(a, b)
                        showDuplicates = false
                    },
                    SheetAction("Keep ${b.name} · merge ${a.name}", hint) {
                        state.mergeContacts(b, a)
                        showDuplicates = false
                    },
                )
            } + listOf(
                SheetAction(
                    if (pairs.isEmpty()) "No duplicates found" else "Close",
                ) { showDuplicates = false },
            ),
            onDismiss = { showDuplicates = false },
        )
    }
}

@Composable
private fun ContactFiltersRow(
    groups: List<ContactGroup>,
    contacts: List<Person>,
    blockedCount: Int,
    filter: ContactFilter,
    onFilter: (ContactFilter) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V3Chip("All", filter == ContactFilter.All, horizontalPadding = 13.dp) {
            onFilter(ContactFilter.All)
        }
        V3Chip(
            "Favorites",
            filter == ContactFilter.Favorites,
            leading = Icons.Filled.Star,
            leadingTint = Color(0xFFB3A384),
            horizontalPadding = 13.dp,
        ) {
            onFilter(ContactFilter.Favorites)
        }
        groups.forEach { group ->
            val count = contacts.count { group.id in it.groupIds }
            V3Chip(
                "${group.name} ($count)",
                filter == ContactFilter.Group(group.id, group.name),
                horizontalPadding = 13.dp,
            ) {
                onFilter(ContactFilter.Group(group.id, group.name))
            }
        }
        V3Chip(
            "Blocked List ($blockedCount)",
            filter == ContactFilter.Blocked,
            horizontalPadding = 13.dp,
        ) {
            onFilter(ContactFilter.Blocked)
        }
    }
}

@Composable
private fun FavouritesCarousel(
    favourites: List<Person>,
    blockedIds: Set<Long>,
    selection: Selection<Person>,
    onOpenPerson: (Person) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        favourites.forEach { person ->
            FavouriteCard(
                person = person,
                blocked = person.id in blockedIds,
                selecting = selection.active,
                selected = selection.contains(person),
                onClick = {
                    if (selection.active) selection.toggle(person)
                    else onOpenPerson(person)
                },
                onLongPress = { selection.start(person) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavouriteCard(
    person: Person,
    blocked: Boolean,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .width(108.dp)
            .height(118.dp)
            .shadow(
                1.5.dp,
                shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.10f),
            )
            .clip(shape)
            .background(V3.Surface)
            .border(if (selected) 1.6.dp else 1.dp, if (selected) V3.Ink else V3.LineSoft, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongPress),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            V3Avatar(
                initials = person.initials,
                photoUri = person.photoUri,
                size = 54,
                background = if (blocked) V3.RedWash else V3.SlateWash,
                contentColor = if (blocked) V3.Red else V3.Ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                person.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (blocked) V3.Red else V3.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            val label = person.primaryLabel()
            if (label.isNotBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    label,
                    fontSize = 10.5.sp,
                    color = V3.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            Icons.Filled.Star,
            contentDescription = "Favourite",
            tint = Color(0xFFB3A384),
            modifier = Modifier.align(Alignment.TopEnd).padding(9.dp).size(13.dp),
        )
        if (selecting) {
            Box(Modifier.align(Alignment.TopStart).padding(8.dp)) {
                SelectionMark(selected)
            }
        }
    }
}

@Composable
private fun SectionHeader(letter: Char, count: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(V3.Bg)
            .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            letter.toString(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = V3.Muted,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersonRow(
    person: Person,
    blocked: Boolean,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onCall: () -> Unit,
    onMessage: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongPress)
                .padding(start = 22.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            V3Avatar(
                initials = person.initials,
                photoUri = person.photoUri,
                size = 44,
                background = if (blocked) V3.RedWash else V3.SlateWash,
                contentColor = if (blocked) V3.Red else V3.Ink,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        person.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = V3.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (person.starred) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = "Favourite",
                            tint = Color(0xFFB3A384),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    if (blocked) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "BLOCKED",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = V3.Red,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                val extra = person.allNumbers.size - 1
                val label = person.primaryLabel()
                Text(
                    buildString {
                        append(formatNumber(person.number))
                        if (label.isNotBlank()) append(" · ").append(label)
                        if (extra > 0) append(" · +").append(extra).append(" more")
                    },
                    fontSize = 11.5.sp,
                    color = V3.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            if (selecting) {
                SelectionMark(selected)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(38.dp).clickable(onClickLabel = "Call ${person.name}") { onCall() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Phone,
                            contentDescription = null,
                            tint = V3.Muted,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    if (person.canText()) {
                        Box(
                            Modifier.size(38.dp).clickable(onClickLabel = "Message ${person.name}") {
                                onMessage()
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = V3.Muted,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .height(1.dp)
                .background(V3.LineSoft),
        )
    }
}
