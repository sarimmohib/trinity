package com.sarim.trinity.call

/** Logical audio output destinations during a voice call. */
enum class CallAudioRouteType {
    EARPIECE,
    SPEAKER,
    BLUETOOTH,
    WIRED_HEADSET,
    STREAMING,
    UNKNOWN,
}

/** One selectable audio route shown in the in-call audio picker and status bar. */
data class CallAudioEndpointOption(
    val id: String,
    val label: String,
    val type: CallAudioRouteType,
    val active: Boolean = false,
)

/** Pure-JVM mirror of Android 14+ CallEndpoint metadata for unit-testable mapping. */
data class CallEndpointSnapshot(
    val id: String,
    val name: String,
    val type: CallAudioRouteType,
)

/**
 * Pure-JVM audio-route normalisation and speaker-toggle selection shared across
 * API 26-33 (CallAudioState) and API 34+ (CallEndpoint).
 */
object CallAudioRouting {

    // Mirrors android.telecom.CallAudioState bitmask constants for pure-JVM testing.
    const val LEGACY_ROUTE_EARPIECE = 0x00000001
    const val LEGACY_ROUTE_BLUETOOTH = 0x00000002
    const val LEGACY_ROUTE_WIRED_HEADSET = 0x00000004
    const val LEGACY_ROUTE_SPEAKER = 0x00000008

    const val ID_EARPIECE = "legacy:earpiece"
    const val ID_WIRED_HEADSET = "legacy:wired"
    const val ID_SPEAKER = "legacy:speaker"
    const val ID_BLUETOOTH_DEFAULT = "bt:default"
    const val ID_BLUETOOTH_PREFIX = "bt:"

    fun defaultLabel(type: CallAudioRouteType): String = when (type) {
        CallAudioRouteType.EARPIECE -> "Earpiece"
        CallAudioRouteType.SPEAKER -> "Speaker"
        CallAudioRouteType.BLUETOOTH -> "Bluetooth"
        CallAudioRouteType.WIRED_HEADSET -> "Wired headset"
        CallAudioRouteType.STREAMING -> "Streaming"
        CallAudioRouteType.UNKNOWN -> "Audio"
    }

    fun shortStatusLabel(type: CallAudioRouteType): String = when (type) {
        CallAudioRouteType.SPEAKER -> "SPEAKER"
        CallAudioRouteType.BLUETOOTH -> "BLUETOOTH"
        CallAudioRouteType.WIRED_HEADSET -> "HEADSET"
        CallAudioRouteType.STREAMING -> "STREAMING"
        CallAudioRouteType.EARPIECE, CallAudioRouteType.UNKNOWN -> "HANDSET"
    }

    fun shortStatusLabel(active: CallAudioEndpointOption?): String =
        shortStatusLabel(active?.type ?: CallAudioRouteType.EARPIECE)

    fun routeTypeFromLegacyRoute(route: Int): CallAudioRouteType = when (route) {
        LEGACY_ROUTE_SPEAKER -> CallAudioRouteType.SPEAKER
        LEGACY_ROUTE_BLUETOOTH -> CallAudioRouteType.BLUETOOTH
        LEGACY_ROUTE_WIRED_HEADSET -> CallAudioRouteType.WIRED_HEADSET
        LEGACY_ROUTE_EARPIECE -> CallAudioRouteType.EARPIECE
        else -> CallAudioRouteType.UNKNOWN
    }

    /**
     * Converts legacy CallAudioState flags and optional connected Bluetooth devices
     * (address -> display name) into an ordered list of user-facing route options.
     */
    fun fromLegacyMask(
        route: Int,
        supportedMask: Int,
        bluetoothDevices: List<Pair<String, String>> = emptyList(),
        activeBluetoothAddress: String? = null,
    ): List<CallAudioEndpointOption> {
        val options = ArrayList<CallAudioEndpointOption>()
        val mask = supportedMask or route

        if ((mask and LEGACY_ROUTE_WIRED_HEADSET) != 0) {
            options += CallAudioEndpointOption(
                id = ID_WIRED_HEADSET,
                label = defaultLabel(CallAudioRouteType.WIRED_HEADSET),
                type = CallAudioRouteType.WIRED_HEADSET,
                active = route == LEGACY_ROUTE_WIRED_HEADSET,
            )
        }
        if ((mask and LEGACY_ROUTE_EARPIECE) != 0) {
            options += CallAudioEndpointOption(
                id = ID_EARPIECE,
                label = defaultLabel(CallAudioRouteType.EARPIECE),
                type = CallAudioRouteType.EARPIECE,
                active = route == LEGACY_ROUTE_EARPIECE,
            )
        }
        if ((mask and LEGACY_ROUTE_BLUETOOTH) != 0 || bluetoothDevices.isNotEmpty()) {
            val btActive = route == LEGACY_ROUTE_BLUETOOTH
            if (bluetoothDevices.isNotEmpty()) {
                val matchedActive = activeBluetoothAddress != null &&
                    bluetoothDevices.any { it.first == activeBluetoothAddress }
                bluetoothDevices.forEachIndexed { index, (address, rawName) ->
                    val label = rawName.trim().ifBlank { defaultLabel(CallAudioRouteType.BLUETOOTH) }
                    val isThisActive = btActive && if (matchedActive) {
                        address == activeBluetoothAddress
                    } else {
                        index == 0
                    }
                    options += CallAudioEndpointOption(
                        id = "$ID_BLUETOOTH_PREFIX$address",
                        label = label,
                        type = CallAudioRouteType.BLUETOOTH,
                        active = isThisActive,
                    )
                }
            } else {
                options += CallAudioEndpointOption(
                    id = ID_BLUETOOTH_DEFAULT,
                    label = defaultLabel(CallAudioRouteType.BLUETOOTH),
                    type = CallAudioRouteType.BLUETOOTH,
                    active = btActive,
                )
            }
        }
        if ((mask and LEGACY_ROUTE_SPEAKER) != 0) {
            options += CallAudioEndpointOption(
                id = ID_SPEAKER,
                label = defaultLabel(CallAudioRouteType.SPEAKER),
                type = CallAudioRouteType.SPEAKER,
                active = route == LEGACY_ROUTE_SPEAKER,
            )
        }
        return options
    }

    /** Converts Android 14+ CallEndpoint snapshots into ordered UI options. */
    fun fromCallEndpointInfo(
        endpoints: List<CallEndpointSnapshot>,
        activeId: String?,
    ): List<CallAudioEndpointOption> = endpoints
        .map { snap ->
            val label = snap.name.trim().ifBlank { defaultLabel(snap.type) }
            CallAudioEndpointOption(
                id = snap.id,
                label = label,
                type = snap.type,
                active = activeId != null && snap.id == activeId,
            )
        }
        .sortedBy { sortOrder(it.type) }

    /**
     * When toggling speaker on or off (from notification or one-tap control), picks the
     * target option: Speaker when turning speaker on, or the best personal audio device
     * (Bluetooth -> Wired headset -> Earpiece) when turning speaker off.
     */
    fun speakerToggleTarget(
        options: List<CallAudioEndpointOption>,
        enableSpeaker: Boolean,
    ): CallAudioEndpointOption? {
        if (options.isEmpty()) return null
        if (enableSpeaker) {
            return options.firstOrNull { it.type == CallAudioRouteType.SPEAKER }
        }
        return options.firstOrNull { it.type == CallAudioRouteType.BLUETOOTH }
            ?: options.firstOrNull { it.type == CallAudioRouteType.WIRED_HEADSET }
            ?: options.firstOrNull { it.type == CallAudioRouteType.EARPIECE }
            ?: options.firstOrNull { it.type != CallAudioRouteType.SPEAKER }
    }

    /** True when the in-call audio tile should open a route picker sheet instead of direct toggle. */
    fun needsPicker(options: List<CallAudioEndpointOption>): Boolean =
        options.size > 2 || options.any {
            it.type == CallAudioRouteType.BLUETOOTH || it.type == CallAudioRouteType.WIRED_HEADSET
        }

    private fun sortOrder(type: CallAudioRouteType): Int = when (type) {
        CallAudioRouteType.WIRED_HEADSET -> 0
        CallAudioRouteType.EARPIECE -> 1
        CallAudioRouteType.BLUETOOTH -> 2
        CallAudioRouteType.SPEAKER -> 3
        CallAudioRouteType.STREAMING -> 4
        CallAudioRouteType.UNKNOWN -> 5
    }
}
