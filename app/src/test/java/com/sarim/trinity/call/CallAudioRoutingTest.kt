package com.sarim.trinity.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallAudioRoutingTest {

    @Test
    fun fromLegacyMask_earpieceAndSpeakerOnly() {
        val options = CallAudioRouting.fromLegacyMask(
            route = CallAudioRouting.LEGACY_ROUTE_EARPIECE,
            supportedMask = CallAudioRouting.LEGACY_ROUTE_EARPIECE or CallAudioRouting.LEGACY_ROUTE_SPEAKER,
        )
        assertEquals(2, options.size)
        assertEquals(CallAudioRouteType.EARPIECE, options[0].type)
        assertTrue(options[0].active)
        assertEquals(CallAudioRouteType.SPEAKER, options[1].type)
        assertFalse(options[1].active)
        assertFalse(CallAudioRouting.needsPicker(options))
    }

    @Test
    fun fromLegacyMask_multipleBluetoothDevicesMarksActiveAddress() {
        val options = CallAudioRouting.fromLegacyMask(
            route = CallAudioRouting.LEGACY_ROUTE_BLUETOOTH,
            supportedMask = CallAudioRouting.LEGACY_ROUTE_EARPIECE or
                CallAudioRouting.LEGACY_ROUTE_SPEAKER or
                CallAudioRouting.LEGACY_ROUTE_BLUETOOTH,
            bluetoothDevices = listOf(
                "AA:BB:CC:00:00:01" to "Pixel Buds",
                "AA:BB:CC:00:00:02" to "Car Audio",
            ),
            activeBluetoothAddress = "AA:BB:CC:00:00:02",
        )
        assertTrue(CallAudioRouting.needsPicker(options))
        val active = options.single { it.active }
        assertEquals("Car Audio", active.label)
        assertEquals("bt:AA:BB:CC:00:00:02", active.id)
        assertEquals("BLUETOOTH", CallAudioRouting.shortStatusLabel(active))
    }

    @Test
    fun fromCallEndpointInfo_sortsAndFallsBackBlankNames() {
        val options = CallAudioRouting.fromCallEndpointInfo(
            endpoints = listOf(
                CallEndpointSnapshot("sp", "", CallAudioRouteType.SPEAKER),
                CallEndpointSnapshot("bt", "AirPods", CallAudioRouteType.BLUETOOTH),
                CallEndpointSnapshot("ep", "Phone Earpiece", CallAudioRouteType.EARPIECE),
            ),
            activeId = "bt",
        )
        assertEquals(
            listOf(CallAudioRouteType.EARPIECE, CallAudioRouteType.BLUETOOTH, CallAudioRouteType.SPEAKER),
            options.map { it.type },
        )
        assertEquals("Speaker", options[2].label)
        assertTrue(options[1].active)
    }

    @Test
    fun speakerToggleTarget_prefersBluetoothThenWiredThenEarpieceWhenTurningSpeakerOff() {
        val withBt = CallAudioRouting.fromLegacyMask(
            route = CallAudioRouting.LEGACY_ROUTE_SPEAKER,
            supportedMask = CallAudioRouting.LEGACY_ROUTE_EARPIECE or
                CallAudioRouting.LEGACY_ROUTE_SPEAKER or
                CallAudioRouting.LEGACY_ROUTE_BLUETOOTH,
            bluetoothDevices = listOf("00:11" to "Headphones"),
        )
        assertEquals(CallAudioRouteType.BLUETOOTH, CallAudioRouting.speakerToggleTarget(withBt, enableSpeaker = false)?.type)
        assertEquals(CallAudioRouteType.SPEAKER, CallAudioRouting.speakerToggleTarget(withBt, enableSpeaker = true)?.type)

        val withWired = CallAudioRouting.fromLegacyMask(
            route = CallAudioRouting.LEGACY_ROUTE_SPEAKER,
            supportedMask = CallAudioRouting.LEGACY_ROUTE_WIRED_HEADSET or CallAudioRouting.LEGACY_ROUTE_SPEAKER,
        )
        assertEquals(CallAudioRouteType.WIRED_HEADSET, CallAudioRouting.speakerToggleTarget(withWired, enableSpeaker = false)?.type)
        assertTrue(CallAudioRouting.needsPicker(withWired))
    }
}
