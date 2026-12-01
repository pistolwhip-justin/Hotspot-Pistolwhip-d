package com.pistolwhip.hotspot

import org.junit.Assert.assertEquals
import org.junit.Test

class ReceivePreflightTest {
    @Test fun wifiOffAlwaysRequiresRadioToBeEnabled() {
        assertEquals(
            ReceivePreflight.Decision.WIFI_OFF,
            ReceivePreflight.decide(false, "DIRECT-WHIP-A15")
        )
        assertEquals(
            ReceivePreflight.Decision.WIFI_OFF,
            ReceivePreflight.decide(false, null)
        )
    }

    @Test fun disconnectedOrOtherWifiShowsConnectionOverlay() {
        assertEquals(
            ReceivePreflight.Decision.CONNECT_TO_DIRECT,
            ReceivePreflight.decide(true, null)
        )
        assertEquals(
            ReceivePreflight.Decision.CONNECT_TO_DIRECT,
            ReceivePreflight.decide(true, "Home-WiFi")
        )
    }

    @Test fun connectedDirectWhipNetworkStartsReceiveFlow() {
        assertEquals(
            ReceivePreflight.Decision.START_RECEIVE,
            ReceivePreflight.decide(true, "DIRECT-WHIP-A15")
        )
    }
}
