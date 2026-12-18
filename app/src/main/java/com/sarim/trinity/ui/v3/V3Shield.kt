package com.sarim.trinity.ui.v3

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.trinity.data.AuditStore
import com.sarim.trinity.data.Rule
import com.sarim.trinity.data.Scope
import com.sarim.trinity.data.ScreeningAction
import com.sarim.trinity.ui.TrinityState
import java.util.Calendar

private data class ShieldRule(
    val title: String,
    val subtitle: String,
    val delete: () -> Unit,
)

@Composable
fun V3ShieldScreen(
    state: TrinityState,
    onSettings: () -> Unit,
    onBlocking: () -> Unit,
    onHeld: () -> Unit,
) {
    val context = LocalContext.current
    val audit = state.audit()
    val weekStart = remember(audit) { startOfDaysAgo(6) }
    val weekAudit = remember(audit, weekStart) { audit.filter { it.at >= weekStart } }
    val blockedCalls = weekAudit.count { it.kind == "CALL" && it.decision == "BLOCKED" }
    val heldTexts = weekAudit.count { (it.kind == "SMS" || it.kind == "MMS") && it.decision == "HELD" }
    val roleHeld = state.holdsDefault(TrinityState.DefaultApp.CallScreening)
    val screening = state.screeningSettings
    val rules = state.blockStore.rules.value
    val fullProtection = roleHeld && screening.screenUnknown && screening.screenPrivate &&
        !rules.isEmpty
    var pendingDelete by remember { mutableStateOf<ShieldRule?>(null) }

    val daily = remember(audit) { dailyCounts(audit, 7) }
    val ruleRows = remember(rules) {
        buildList {
            rules.names.forEach { rule ->
                add(ShieldRule(rule.value, "Name · " + scopeText(rule.scope)) { state.blockStore.removeName(rule.value) })
            }
            rules.numbers.forEach { rule ->
                add(ShieldRule(rule.value, "Number · " + scopeText(rule.scope)) { state.blockStore.removeNumber(rule.value) })
            }
            rules.keywords.forEach { keyword ->
                add(ShieldRule("\"" + keyword + "\"", "Keyword · texts") { state.blockStore.removeKeyword(keyword) })
            }
            rules.combined.forEach { rule ->
                add(
                    ShieldRule(rule.summary, "Combined · " + scopeText(rule.scope)) {
                        state.blockStore.removeCombined(rule)
                    },
                )
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 22.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Trinity Shield", fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp, color = V3.Ink)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Call & message protection", fontSize = 15.sp, color = V3.Muted)
                    Spacer(Modifier.width(10.dp))
                    StatusPill(
                        if (fullProtection) "ACTIVE · FULL PROTECTION" else if (roleHeld) "ACTIVE · LIMITED" else "ROLE NEEDED",
                        fullProtection,
                    )
                }
            }
            V3IconCircle(
                icon = Icons.Outlined.Settings,
                contentDescription = "Settings",
                onClick = onSettings,
                border = Color.Transparent,
                background = Color.Transparent,
            )
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 96.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            HeroCard(
                blockedCalls = blockedCalls,
                heldTexts = heldTexts,
                daily = daily,
                onHistory = onBlocking,
            )

            if (!roleHeld) {
                Spacer(Modifier.height(10.dp))
                RoleCard(onGrant = { state.requestDefaultApp(TrinityState.DefaultApp.CallScreening, context) })
            }

            Spacer(Modifier.height(10.dp))
            V3Card(padding = 0.dp) {
                ToggleRow(
                    title = "Block Unknown Numbers",
                    subtitle = "Act on callers with no saved contact name.",
                    checked = screening.screenUnknown,
                ) { state.setScreening(screening.copy(screenUnknown = it)) }
                Hairline()
                ToggleRow(
                    title = "Block Private / Hidden Caller ID",
                    subtitle = "Act when the network withholds the caller's number.",
                    checked = screening.screenPrivate,
                ) { state.setScreening(screening.copy(screenPrivate = it)) }
                Hairline()
                ToggleRow(
                    title = "Reject instead of silence",
                    subtitle = "Send screened callers straight to voicemail.",
                    checked = screening.action == ScreeningAction.REJECT,
                ) { state.setScreening(screening.copy(action = if (it) ScreeningAction.REJECT else ScreeningAction.SILENCE)) }
                Hairline()
                ToggleRow(
                    title = "Hide matched calls",
                    subtitle = "Keep matched calls out of Recents entirely.",
                    checked = rules.hideMatchedCalls,
                ) { state.blockStore.setHideMatchedCalls(it) }
            }

            Spacer(Modifier.height(18.dp))
            V3SectionLabel("CUSTOM BLOCKING RULES", trailing = ruleRows.size.toString())
            Spacer(Modifier.height(10.dp))
            AddRuleRow(onClick = onBlocking)
            ruleRows.take(4).forEach { row ->
                Spacer(Modifier.height(8.dp))
                RuleCard(row) { pendingDelete = row }
            }
            if (ruleRows.size > 4) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onBlocking() }
                        .padding(vertical = 10.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "+" + (ruleRows.size - 4) + " more rules in the full editor",
                        fontSize = 13.sp,
                        color = V3.Muted,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            V3SectionLabel("HELD TEXTS")
            Spacer(Modifier.height(10.dp))
            V3Card(onClick = onHeld) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(V3.GreenWash), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = V3.Green, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (state.held.isEmpty()) "No held texts" else state.held.size.toString() + " texts waiting for review",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = V3.Ink,
                        )
                        Text("Held messages never reach your inbox.", fontSize = 12.sp, color = V3.Muted)
                    }
                    Icon(Icons.AutoMirrored.Outlined.ArrowForwardIos, contentDescription = null, tint = V3.Faint, modifier = Modifier.size(14.dp))
                }
            }

            Spacer(Modifier.height(18.dp))
            V3SectionLabel("ON THIS DEVICE")
            Spacer(Modifier.height(10.dp))
            V3Card {
                Text("Rules that never leave your phone", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Trinity matches names, numbers and keywords locally. There is no spam database download, no account and no analytics.",
                    fontSize = 12.5.sp,
                    color = V3.Muted,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(V3.Green))
                    Spacer(Modifier.width(6.dp))
                    Mono("NO NETWORK ACCESS NEEDED", size = 9, spacing = 1.1f, color = V3.Green)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    pendingDelete?.let { row ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Remove this rule?") },
            text = { Text(row.title) },
            confirmButton = {
                TextButton(onClick = {
                    row.delete()
                    state.refresh()
                    pendingDelete = null
                }) { Text("Remove", color = V3.Red) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Keep") }
            },
            containerColor = V3.Surface,
        )
    }
}

@Composable
private fun StatusPill(text: String, active: Boolean) {
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) V3.GreenWash else Color(0xFFFDF3E3))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Shield,
            contentDescription = null,
            tint = if (active) V3.Green else V3.Amber,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            fontFamily = V3.Mono,
            fontSize = 8.sp,
            letterSpacing = 0.8.sp,
            color = if (active) V3.GreenDeep else V3.Amber,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun HeroCard(blockedCalls: Int, heldTexts: Int, daily: List<Int>, onHistory: () -> Unit) {
    V3Card(padding = 0.dp) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(V3.Green),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    when {
                        blockedCalls == 0 && heldTexts == 0 -> "Nothing blocked this week"
                        else -> blockedCalls.toString() + " calls blocked · " + heldTexts + " texts quarantined"
                    },
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = V3.Ink,
                    lineHeight = 23.sp,
                )
                Text("This week", fontSize = 12.sp, color = V3.Muted)
            }
        }
        if (blockedCalls == 0 && heldTexts == 0) {
            Text(
                "No blocked calls or held texts in the last seven days.",
                fontSize = 13.sp,
                color = V3.Muted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
            )
        } else {
            Sparkline(
                values = daily,
                modifier = Modifier.fillMaxWidth().height(74.dp).padding(start = 16.dp, end = 16.dp, top = 14.dp),
            )
        }
        Hairline()
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onHistory() }
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("View block history", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Outlined.ArrowForwardIos, contentDescription = null, tint = V3.Faint, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun RoleCard(onGrant: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFFDF3E3))
            .border(1.dp, Color(0xFFF0DFC0), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Shield, contentDescription = null, tint = V3.Amber, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Call screening role is off", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink)
            Text("Android only sends calls to Trinity once this role is granted.", fontSize = 11.5.sp, color = V3.Muted, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "GRANT",
            fontFamily = V3.Mono,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Bold,
            color = V3.GreenDeep,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .clickable { onGrant() }
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.5.sp, color = V3.Muted, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(12.dp))
        V3Switch(checked, onChange)
    }
}

@Composable
private fun Hairline() {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp).height(1.dp).background(V3.LineSoft))
}

@Composable
private fun AddRuleRow(onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(V3.Surface.copy(alpha = 0.4f))
            .border(1.dp, V3.Line, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Add, contentDescription = null, tint = V3.Green, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text("Add blocking rule", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = V3.Ink)
    }
}

@Composable
private fun RuleCard(row: ShieldRule, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(V3.Surface)
            .border(1.dp, V3.Line, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(row.subtitle, fontSize = 11.5.sp, color = V3.Muted)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(V3.Green))
                Spacer(Modifier.width(5.dp))
                Text("Active", fontFamily = V3.Mono, fontSize = 9.sp, letterSpacing = 0.8.sp, color = V3.Green)
            }
        }
        Box(
            Modifier.size(36.dp).clip(CircleShape).clickable { onDelete() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = V3.Muted, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun Sparkline(values: List<Int>, modifier: Modifier = Modifier) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val stepX = if (values.size > 1) w / (values.size - 1) else w
        val points = values.mapIndexed { index, value ->
            Offset(index * stepX, h - (value.toFloat() / max) * (h - 8.dp.toPx()) - 2.dp.toPx())
        }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }
        drawPath(
            fill,
            Brush.verticalGradient(listOf(V3.Green.copy(alpha = 0.16f), V3.Green.copy(alpha = 0f))),
        )
        drawPath(line, V3.Green.copy(alpha = 0.55f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        val last = points.last()
        drawCircle(V3.Green, radius = 3.5.dp.toPx(), center = last)
        drawCircle(Color.White, radius = 1.6.dp.toPx(), center = last)
    }
}

private fun scopeText(scope: Scope): String = when (scope) {
    Scope.Both -> "calls & texts"
    Scope.Texts -> "texts only"
    Scope.Calls -> "calls only"
}

private fun startOfDaysAgo(days: Int): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -days)
}.timeInMillis

private fun dailyCounts(audit: List<AuditStore.Entry>, days: Int): List<Int> {
    val now = Calendar.getInstance()
    val values = IntArray(days)
    audit.forEach { entry ->
        if (entry.decision != "BLOCKED" && entry.decision != "HELD") return@forEach
        val entryDay = Calendar.getInstance().apply {
            timeInMillis = entry.at
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diff = ((now.timeInMillis - entryDay.timeInMillis) / 86_400_000L).toInt()
        if (diff in 0 until days) values[days - 1 - diff]++
    }
    return values.toList()
}
