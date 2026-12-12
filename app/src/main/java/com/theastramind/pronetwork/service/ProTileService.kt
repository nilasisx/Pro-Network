package com.theastramind.pronetwork.service

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.theastramind.pronetwork.MainActivity

class ProTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileVisuals()
    }

    override fun onClick() {
        super.onClick()
        val controller = ProNetworkController(applicationContext)
        val currentlyActive = VpnStateHolder.isServiceRunning.get() ||
            VpnStateHolder.state.value.isActive

        if (currentlyActive) {
            controller.stopOptimization()
            applyTileState(isActive = false, subtitleText = "Standby")
        } else {
            val consentIntent = VpnService.prepare(this)
            if (consentIntent != null) {
                openAppForConsent()
            } else {
                controller.startOptimization()
                applyTileState(isActive = true, subtitleText = "Firewall Active")
            }
        }
    }

    private fun syncTileVisuals() {
        val state = VpnStateHolder.state.value
        val active = VpnStateHolder.isServiceRunning.get() && state.isActive
        val subtitle = when {
            !active -> "Standby"
            state.activeAppNames.isNotEmpty() -> state.activeAppNames.first()
            else -> "Firewall Active"
        }
        applyTileState(isActive = active, subtitleText = subtitle)
    }

    private fun applyTileState(isActive: Boolean, subtitleText: String) {
        val tile = qsTile ?: return
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Pro Network"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitleText
        }
        tile.updateTile()
    }

    private fun openAppForConsent() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_REQUEST_VPN_START, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                201,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launchIntent)
        }
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            try {
                requestListeningState(
                    context,
                    ComponentName(context, ProTileService::class.java)
                )
            } catch (_: Exception) {
            }
        }
    }
}
