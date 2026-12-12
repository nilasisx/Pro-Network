package com.theastramind.pronetwork.service

import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import com.theastramind.pronetwork.domain.model.VpnState
import com.theastramind.pronetwork.domain.model.VpnStatus
import kotlinx.coroutines.flow.StateFlow

class ProNetworkController(private val appContext: Context) {

    val vpnState: StateFlow<VpnState> = VpnStateHolder.state

    fun prepareVpn(): Intent? = VpnService.prepare(appContext)

    fun startOptimization() {
        VpnStateHolder.clearError()
        val intent = Intent(appContext, ProVpnService::class.java).apply {
            action = ProVpnService.ACTION_START
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    fun stopOptimization() {
        val activeService = ProVpnService.activeInstance
        if (activeService != null) {
            // Directly close TUN interface and remove foreground notification even while
            // Android's system Vpn service holds a BIND_VPN_SERVICE binding.
            activeService.requestImmediateStop()
        } else {
            try {
                appContext.stopService(Intent(appContext, ProVpnService::class.java))
            } catch (_: Exception) {
            }
        }

        VpnStateHolder.isServiceRunning.set(false)
        VpnStateHolder.update(VpnState(status = VpnStatus.OFF))
        ProTileService.requestTileUpdate(appContext)
    }

    fun refreshRulesIfActive() {
        if (VpnStateHolder.isServiceRunning.get()) {
            val intent = Intent(appContext, ProVpnService::class.java).apply {
                action = ProVpnService.ACTION_REFRESH
            }
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    fun clearError() {
        VpnStateHolder.clearError()
    }
}
