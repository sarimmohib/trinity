package com.sarim.trinity.call

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Headset
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VolumeUp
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.sarim.trinity.data.BlockMatcher
import com.sarim.trinity.data.ContactsRepository
import com.sarim.trinity.ui.formatNumber
import com.sarim.trinity.ui.v3.V3
import com.sarim.trinity.ui.v3.V3Avatar
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

private const val ENDED_HOLD_MS = 2_500L

@Composable
fun V3CallSurface(onClose: () -> Unit) {
    val calls = CallUi.calls
    val primary = CallUi.live
    val finished = CallUi.last
    val call = primary ?: finished
    val over = call?.ended == true
    var seen by remember { mutableStateOf(false) }
    var answeredAt by remember { mutableStateOf(0L) }
    var clock by remember { mutableStateOf(0L) }
    var keys by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf("") }
    var audioOpen by remember { mutableStateOf(false) }
    var addOpen by remember { mutableStateOf(false) }

    LaunchedEffect(calls.isNotEmpty(), finished) {
        when {
            calls.isNotEmpty() -> seen = true
            finished != null -> {
                delay(ENDED_HOLD_MS)
                onClose()
            }
            seen -> onClose()
        }
    }

    LaunchedEffect(call?.active) {
        if (call?.active == true) {
            val now = SystemClock.elapsedRealtime()
            answeredAt = if (call.connectTime > 0L) {
                now - (System.currentTimeMillis() - call.connectTime).coerceAtLeast(0L)
            } else {
                now
            }
            while (true) {
                clock = SystemClock.elapsedRealtime()
                delay(500)
            }
        } else {
            answeredAt = 0L
        }
    }

    val seconds = if (answeredAt == 0L) 0 else ((clock - answeredAt) / 1000L).toInt()
    val endpoints = CallUi.audioEndpoints
    val activeEndpoint = CallUi.activeAudioEndpoint
    val routeType = activeEndpoint?.type ?: call?.audioRoute ?: CallAudioRouteType.EARPIECE
    val routeLabel = when (routeType) {
        CallAudioRouteType.BLUETOOTH -> activeEndpoint?.label ?: "Bluetooth"
        CallAudioRouteType.WIRED_HEADSET -> "Headset"
        CallAudioRouteType.SPEAKER -> "Speaker"
        else -> "Earpiece"
    }
    val status = when {
        call == null || call.ended -> "CALL ENDED"
        call.ringing -> "INCOMING CALL"
        call.holding -> "ON HOLD"
        call.active -> "CONNECTED"
        else -> "CALLING"
    }
    val context = LocalContext.current
    // The live call only carries a name and number, so look the contact up in the
    // device's own address book to show their real photo when there is one.
    val photoUri by produceState<String?>(null, call?.number) {
        val number = call?.number
        value = if (number.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    ContactsRepository(context).load()
                        .firstOrNull { person -> person.allNumbers.any { BlockMatcher.sameNumber(it.number, number) } }
                        ?.photoUri
                }.getOrNull()
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(V3.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(V3.GreenWash)
                .border(1.dp, Color(0xFFCBEBDA), RoundedCornerShape(20.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Shield, contentDescription = null, tint = V3.Green, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                (status + " · " + routeLabel).uppercase(),
                fontFamily = V3.Mono,
                fontSize = 8.5.sp,
                letterSpacing = 1.1.sp,
                color = V3.GreenDeep,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(Modifier.height(26.dp))
        CallAvatar(initialsOf(call?.name), photoUri, size = 122)
        Spacer(Modifier.height(18.dp))
        Text(
            call?.name ?: formatNumber(call?.number.orEmpty()).ifBlank { "Unknown caller" },
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
            color = V3.Ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        if (call?.name != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                formatNumber(call.number),
                fontSize = 13.sp,
                color = V3.Muted,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            if (call?.ringing == true) "Incoming · " + routeLabel else routeLabel,
            fontSize = 12.sp,
            color = V3.Muted,
        )

        Spacer(Modifier.height(14.dp))
        Text(
            when {
                call?.ended == true -> call.outcome
                call?.ringing == true -> "RINGING"
                call?.holding == true -> "ON HOLD"
                call?.active == true -> duration(seconds)
                else -> "CALLING…"
            },
            fontFamily = FontFamily.Monospace,
            fontSize = if (call?.ended == true) 22.sp else 40.sp,
            letterSpacing = 1.sp,
            color = V3.Ink,
        )

        Spacer(Modifier.weight(1f))

        if (!over && call?.ringing != true) {
            val holdEnabled = call?.canHold == true || call?.holding == true
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    CallTile(
                        label = if (call?.muted == true) "UNMUTE" else "MUTE",
                        icon = if (call?.muted == true) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                        active = call?.muted == true,
                        modifier = Modifier.weight(1f),
                    ) { TrinityInCallService.mute(call?.muted != true) }
                    CallTile(
                        label = when (routeType) {
                            CallAudioRouteType.BLUETOOTH -> "BLUETOOTH"
                            CallAudioRouteType.WIRED_HEADSET -> "HEADSET"
                            CallAudioRouteType.SPEAKER -> "SPEAKER"
                            else -> "AUDIO"
                        },
                        icon = when (routeType) {
                            CallAudioRouteType.BLUETOOTH -> Icons.Outlined.BluetoothAudio
                            CallAudioRouteType.WIRED_HEADSET -> Icons.Outlined.Headset
                            else -> Icons.Outlined.VolumeUp
                        },
                        active = routeType == CallAudioRouteType.SPEAKER || routeType == CallAudioRouteType.BLUETOOTH,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (CallAudioRouting.needsPicker(endpoints)) audioOpen = true
                        else TrinityInCallService.speaker(call?.speaker != true)
                    }
                    CallTile(
                        label = "KEYPAD",
                        icon = Icons.Outlined.Dialpad,
                        active = keys,
                        modifier = Modifier.weight(1f),
                    ) { keys = true }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    CallTile(
                        label = if (call?.holding == true) "RESUME" else "HOLD",
                        icon = if (call?.holding == true) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        active = call?.holding == true,
                        enabled = holdEnabled,
                        modifier = Modifier.weight(1f),
                    ) { if (holdEnabled) TrinityInCallService.toggleHold() }
                    CallTile(
                        label = "ADD CALL",
                        icon = Icons.Outlined.PersonAdd,
                        active = false,
                        enabled = call?.active == true,
                        modifier = Modifier.weight(1f),
                    ) { if (call?.active == true) addOpen = true }
                    CallTile(
                        label = "MESSAGE",
                        icon = Icons.Outlined.Message,
                        active = false,
                        modifier = Modifier.weight(1f),
                    ) {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + call?.number.orEmpty()))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                }
            }

            if (calls.size > 1) {
                Spacer(Modifier.height(9.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(V3.Surface)
                        .border(1.dp, V3.Line, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        calls.size.toString() + " calls on this line",
                        fontSize = 13.sp,
                        color = V3.Ink,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "MERGE",
                        fontFamily = V3.Mono,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp,
                        color = V3.GreenDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { TrinityInCallService.merge() }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when {
            over -> EndPill(label = "DONE", color = V3.Ink) { onClose() }
            call?.ringing == true -> Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EndPill(label = "DECLINE", color = Color(0xFFFDECEA), contentColor = V3.Red, modifier = Modifier.weight(1f)) {
                    TrinityInCallService.decline()
                }
                EndPill(label = "ANSWER", color = V3.Green, contentColor = Color.White, modifier = Modifier.weight(1f)) {
                    TrinityInCallService.answer()
                }
            }
            else -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                EndPill(label = "END CALL", color = Color(0xFFE4483F), contentColor = Color.White) {
                    TrinityInCallService.hangUp()
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    if (call?.active == true) "Tap to hang up · " + duration(seconds) + " elapsed" else "Tap to cancel",
                    fontSize = 11.5.sp,
                    color = V3.Muted,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }

    if (keys) {
        Dialog(onDismissRequest = { keys = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(V3.Surface)
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Keypad", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink)
                Spacer(Modifier.height(10.dp))
                listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("*", "0", "#"),
                ).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { key ->
                            Box(
                                Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(V3.Bg)
                                    .border(1.dp, V3.Line, CircleShape)
                                    .clickable {
                                        TrinityInCallService.tone(key.first())
                                        sent += key
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(key, fontSize = 22.sp, color = V3.Ink)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text(
                    if (sent.isEmpty()) "No digits sent" else "Sent · " + sent,
                    fontFamily = V3.Mono,
                    fontSize = 9.sp,
                    letterSpacing = 0.8.sp,
                    color = V3.Muted,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "CLOSE",
                    fontFamily = V3.Mono,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    color = V3.GreenDeep,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { keys = false }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }

    if (audioOpen && endpoints.isNotEmpty()) {
        Dialog(onDismissRequest = { audioOpen = false }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(V3.Surface)
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    "AUDIO OUTPUT",
                    fontFamily = V3.Mono,
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp,
                    color = V3.Muted,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
                endpoints.forEach { endpoint ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                TrinityInCallService.selectAudioRoute(endpoint.id)
                                audioOpen = false
                            }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            when (endpoint.type) {
                                CallAudioRouteType.BLUETOOTH -> Icons.Outlined.BluetoothAudio
                                CallAudioRouteType.WIRED_HEADSET -> Icons.Outlined.Headset
                                CallAudioRouteType.SPEAKER -> Icons.Outlined.VolumeUp
                                else -> Icons.Outlined.VolumeUp
                            },
                            contentDescription = null,
                            tint = if (endpoint.active) V3.Green else V3.Muted,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            endpoint.label,
                            fontSize = 15.sp,
                            color = V3.Ink,
                            modifier = Modifier.weight(1f),
                        )
                        if (endpoint.active) {
                            Text("ACTIVE", fontFamily = V3.Mono, fontSize = 9.sp, letterSpacing = 0.8.sp, color = V3.Green)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }

    if (addOpen) {
        AddCallDialog(
            onDismiss = { addOpen = false },
            onAdd = { number ->
                addOpen = false
                TrinityInCallService.addCall(number)
            },
        )
    }
}

@Composable
private fun CallAvatar(initials: String, photoUri: String?, size: Int) {
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White, radius = this.size.minDimension / 2f)
            drawArc(
                color = V3.Green,
                startAngle = -70f,
                sweepAngle = 300f,
                useCenter = false,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        V3Avatar(
            initials = initials,
            photoUri = photoUri,
            size = size - 14,
            background = V3.GreenWash,
            contentColor = V3.GreenDeep,
        )
    }
}

@Composable
private fun CallTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) V3.Green else V3.Surface)
            .border(1.dp, if (active) V3.Green else V3.Line, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { onClick() },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = when {
                !enabled -> V3.Faint
                active -> Color.White
                else -> V3.Ink
            },
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(7.dp))
        Text(
            label,
            fontFamily = V3.Mono,
            fontSize = 8.5.sp,
            letterSpacing = 0.8.sp,
            fontWeight = FontWeight.SemiBold,
            color = when {
                !enabled -> V3.Faint
                active -> Color.White
                else -> V3.Ink
            },
        )
    }
}

@Composable
private fun EndPill(
    label: String,
    color: Color,
    contentColor: Color = Color.White,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit,
) {
    Row(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(color)
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (label == "END CALL" || label == "DECLINE") {
            Icon(Icons.Outlined.CallEnd, contentDescription = null, tint = contentColor, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = contentColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AddCallDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(V3.Surface)
                .padding(20.dp),
        ) {
            Text("Add a call", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = V3.Ink)
            Spacer(Modifier.height(4.dp))
            Text("Dials the number and puts this call on hold.", fontSize = 12.sp, color = V3.Muted)
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(V3.Bg)
                    .border(1.dp, V3.Line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                if (value.isEmpty()) Text("Phone number", fontSize = 15.sp, color = V3.Faint)
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 16.sp, color = V3.Ink),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "CANCEL",
                    fontFamily = V3.Mono,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    color = V3.Muted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "CALL",
                    fontFamily = V3.Mono,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (value.isNotBlank()) V3.Green else V3.Faint)
                        .clickable(enabled = value.isNotBlank()) { onAdd(value.trim()) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
    }
}

private fun duration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}

private fun initialsOf(name: String?): String {
    val source = name?.trim().orEmpty()
    if (source.isEmpty()) return "?"
    val parts = source.split(" ").filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> (parts.first().take(1) + parts.last().take(1)).uppercase()
        else -> source.take(2).uppercase()
    }
}
