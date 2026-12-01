package com.pistolwhip.hotspot

/**
 * Determines the next UI action when the dashboard Receive toggle is enabled.
 * The DIRECT-WHIP SSID is required before requesting VPN consent.
 */
object ReceivePreflight {
    enum class Decision {
        WIFI_OFF,
        CONNECT_TO_DIRECT,
        START_RECEIVE
    }

    fun decide(wifiEnabled: Boolean, connectedDirectSsid: String?): Decision {
        if (!wifiEnabled) return Decision.WIFI_OFF
        return if (connectedDirectSsid?.startsWith(WifiCredentialRules.SSID_PREFIX) == true) {
            Decision.START_RECEIVE
        } else {
            Decision.CONNECT_TO_DIRECT
        }
    }
}
