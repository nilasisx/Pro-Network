package com.theastramind.pronetwork.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class VpnActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == ACTION_DISCONNECT_VPN) {
            ProNetworkController(context.applicationContext).stopOptimization()
        }
    }

    companion object {
        const val ACTION_DISCONNECT_VPN = "com.theastramind.pronetwork.action.DISCONNECT_VPN"
    }
}
