package com.sarim.trinity.ui.v3

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import kotlin.math.cos
import kotlin.math.sin

/** The 2026 redesign palette: warm paper, white cards, one emerald accent. */
object V3 {
    val Bg = Color(0xFFF6F3EB)
    val Screen = Color(0xFFFBFAF5)
    val Surface = Color(0xFFFFFFFF)
    val Ink = Color(0xFF121815)
    val Muted = Color(0xFF6B726C)
    val Faint = Color(0xFF9AA19B)
    val Line = Color(0xFFE8E4D8)
    val LineSoft = Color(0xFFF0EDE3)
    val Green = Color(0xFF16A36A)
    val GreenDeep = Color(0xFF0B7A50)
    val GreenWash = Color(0xFFE7F6EE)
    val Red = Color(0xFFB3261E)
    val RedWash = Color(0xFFFCEBE8)
    val Amber = Color(0xFFD99A2B)
    val SlateWash = Color(0xFFEDF0EC)
    val Mono = FontFamily.Monospace
}

@Composable
fun Mono(
    text: String,
    color: Color = V3.Faint,
    size: Int = 9,
    spacing: Float = 1.3f,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color,
        fontFamily = V3.Mono,
        fontSize = size.sp,
        letterSpacing = spacing.sp,
        fontWeight = weight,
    )
}

@Composable
fun V3Header(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.2).sp,
                color = V3.Ink,
                lineHeight = 40.sp,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 15.sp, color = V3.Muted)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Box(Modifier.padding(top = 4.dp)) { trailing() }
        }
    }
}

@Composable
fun V3SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onSearch: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(V3.Surface)
            .border(1.dp, V3.Line, RoundedCornerShape(26.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = V3.Muted, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(11.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, fontSize = 15.sp, color = V3.Faint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 15.sp, color = V3.Ink),
                cursorBrush = SolidColor(V3.Green),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun V3Chip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    dot: Color? = null,
    leading: ImageVector? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(if (selected) V3.Ink else V3.Surface)
            .border(1.dp, if (selected) V3.Ink else V3.Line, RoundedCornerShape(19.dp))
            .clickable { onClick() }
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (dot != null) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(7.dp))
        }
        if (leading != null) {
            Icon(
                leading,
                contentDescription = null,
                tint = if (selected) V3.Surface else V3.Ink,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) V3.Surface else V3.Ink,
            maxLines = 1,
        )
    }
}

@Composable
fun V3SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Mono(text, size = 10, spacing = 1.5f)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(V3.LineSoft))
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Mono(trailing, size = 10, spacing = 1.2f)
        }
    }
}

@Composable
fun V3Card(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .shadow(2.dp, shape, clip = false)
            .clip(shape)
            .background(V3.Surface)
            .border(1.dp, V3.Line, shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun V3Switch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier
            .width(50.dp)
            .height(30.dp)
            .clip(shape)
            .background(if (checked) V3.Green else Color(0xFFD7DBD5))
            .clickable { onCheckedChange(!checked) },
    ) {
        Box(
            Modifier
                .padding(3.dp)
                .size(24.dp)
                .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
fun V3IconCircle(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    tint: Color = V3.Ink,
    background: Color = V3.Surface,
    border: Color = V3.Line,
    size: Int = 42,
    iconSize: Int = 20,
) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, border, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize.dp))
    }
}

@Composable
fun V3Fab(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    val shape = CircleShape
    Box(
        Modifier
            .padding(20.dp)
            .size(58.dp)
            .shadow(8.dp, shape, clip = false)
            .clip(shape)
            .background(V3.Green)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

/** Three interlocking rings: a small, drawn triquetra for the wordmark. */
@Composable
fun TrinityMark(modifier: Modifier = Modifier, color: Color = V3.Ink, stroke: Float = 2.2f) {
    Canvas(modifier) {
        val strokePx = stroke * density
        val radius = size.minDimension * 0.27f
        val center = Offset(size.width / 2f, size.height / 2f)
        val push = radius * 0.62f
        repeat(3) { i ->
            val angle = Math.toRadians((-90 + i * 120).toDouble())
            val c = Offset(center.x + cos(angle).toFloat() * push, center.y + sin(angle).toFloat() * push)
            drawCircle(color, radius = radius, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(strokePx))
        }
    }
}

@Composable
fun V3BottomBar(selected: Int, unread: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(V3.Screen)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(V3.Line))
        Row(
            Modifier.fillMaxWidth().height(74.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tabs = listOf(
                Triple("Dialer", Icons.Outlined.Dialpad, 0),
                Triple("Recents", Icons.Outlined.Schedule, 1),
                Triple("Contacts", Icons.Outlined.PeopleOutline, 2),
                Triple("Messages", Icons.AutoMirrored.Outlined.Chat, 3),
                Triple("Settings", Icons.Outlined.Settings, 4),
            )
            tabs.forEach { (label, icon, index) ->
                val active = selected == index
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.height(3.dp).width(26.dp).clip(RoundedCornerShape(2.dp)).background(if (active) V3.Green else Color.Transparent))
                    Spacer(Modifier.height(7.dp))
                    Box {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (active) V3.Green else V3.Muted,
                            modifier = Modifier.size(24.dp),
                        )
                        if (index == 3 && unread > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(start = 14.dp)
                                    .height(15.dp)
                                    .width(if (unread > 9) 20.dp else 15.dp)
                                    .clip(CircleShape)
                                    .background(V3.Green),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (unread > 99) "99" else unread.toString(),
                                    color = Color.White,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        label,
                        fontSize = 11.sp,
                        color = if (active) V3.Green else V3.Muted,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
