package com.smurfik.vpn

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.StringReader

data class TunnelStats(
    val rxBytes: Long,
    val txBytes: Long,
    val latestHandshakeEpochMillis: Long
)

/** Adapter around the WireGuard Android tunnel backend. */
class WireGuardController(context: Context) {
    private val backend = GoBackend(context.applicationContext)
    private val tunnel = object : Tunnel {
        override fun getName(): String = "smurfik"
        override fun onStateChange(newState: Tunnel.State) = Unit
    }

    fun connect(configText: String) {
        val config = Config.parse(StringReader(configText).buffered())
        backend.setState(tunnel, Tunnel.State.UP, config)
    }

    fun disconnect() {
        backend.setState(tunnel, Tunnel.State.DOWN, null)
    }

    fun getStats(): TunnelStats {
        val stats = backend.getStatistics(tunnel)
        var latestHandshake = 0L
        for (peerKey in stats.peers()) {
            val peerStats = stats.peer(peerKey) ?: continue
            if (peerStats.latestHandshakeEpochMillis() > latestHandshake) {
                latestHandshake = peerStats.latestHandshakeEpochMillis()
            }
        }
        return TunnelStats(stats.totalRx(), stats.totalTx(), latestHandshake)
    }
}
