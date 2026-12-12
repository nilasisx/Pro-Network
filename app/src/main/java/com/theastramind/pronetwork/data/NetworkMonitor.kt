package com.theastramind.pronetwork.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.theastramind.pronetwork.domain.model.NetworkTelemetry
import com.theastramind.pronetwork.domain.model.NetworkType
import com.theastramind.pronetwork.domain.model.UsageDataInsight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class NetworkMonitor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private val networkStatsManager =
        context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private data class PhysicalNetworkSnapshot(
        val isConnected: Boolean = false,
        val networkType: NetworkType = NetworkType.OFFLINE,
        val networkTypeLabel: String = NetworkType.OFFLINE.label,
        val signalBars: Int = 0,
        val linkDownstreamMbps: Double = 0.0,
        val linkUpstreamMbps: Double = 0.0
    )

    private data class ThroughputSample(
        val rxMbps: Double = 0.0,
        val txMbps: Double = 0.0
    )

    fun observeTelemetry(trafficMonitoringEnabledFlow: Flow<Boolean>): Flow<NetworkTelemetry> {
        val networkFlow = observePhysicalNetwork()
        val throughputFlow = observeThroughput(trafficMonitoringEnabledFlow)

        return combine(
            networkFlow,
            throughputFlow,
            trafficMonitoringEnabledFlow
        ) { net, speed, monitoringEnabled ->
            val hasUsagePerm = hasUsageStatsPermission()
            val refreshedNet = if (net.networkType == NetworkType.WIFI) {
                enrichWithLiveWifiInfo(net, null)
            } else {
                net
            }
            NetworkTelemetry(
                isConnected = refreshedNet.isConnected,
                networkType = refreshedNet.networkType,
                networkTypeLabel = refreshedNet.networkTypeLabel,
                signalBars = refreshedNet.signalBars,
                linkDownstreamMbps = refreshedNet.linkDownstreamMbps,
                linkUpstreamMbps = refreshedNet.linkUpstreamMbps,
                measuredDownstreamMbps = if (monitoringEnabled && refreshedNet.isConnected) speed.rxMbps else 0.0,
                measuredUpstreamMbps = if (monitoringEnabled && refreshedNet.isConnected) speed.txMbps else 0.0,
                isTrafficMonitoringActive = monitoringEnabled,
                hasUsageStatsPermission = hasUsagePerm,
                usageInsight = null
            )
        }.distinctUntilChanged()
    }

    private fun observePhysicalNetwork(): Flow<PhysicalNetworkSnapshot> = callbackFlow {
        val activeNetworks = ConcurrentHashMap<Network, NetworkCapabilities>()

        fun emitCurrentBest() {
            val bestCaps = selectBestNetworkCapabilities(activeNetworks)
            trySend(buildSnapshot(bestCaps))
        }

        // Seed initial state synchronously
        @Suppress("DEPRECATION")
        val existing = connectivityManager.allNetworks
        for (network in existing) {
            val caps = connectivityManager.getNetworkCapabilities(network)
            if (caps != null &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            ) {
                activeNetworks[network] = caps
            }
        }
        emitCurrentBest()

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()

        val callback = createNetworkCallback(
            onUpdated = { network, caps ->
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) {
                    activeNetworks[network] = caps
                } else {
                    activeNetworks.remove(network)
                }
                emitCurrentBest()
            },
            onAvailableNetwork = { network ->
                connectivityManager.getNetworkCapabilities(network)?.let {
                    activeNetworks[network] = it
                }
                emitCurrentBest()
            },
            onRemoved = { network ->
                activeNetworks.remove(network)
                emitCurrentBest()
            },
            onNone = { emitCurrentBest() }
        )

        try {
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            emitCurrentBest()
        }

        awaitClose {
            try {
                connectivityManager.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
            activeNetworks.clear()
        }
    }.distinctUntilChanged()

    private fun selectBestNetworkCapabilities(
        networks: Map<Network, NetworkCapabilities>
    ): NetworkCapabilities? {
        if (networks.isEmpty()) return null
        val values = networks.values
        return values.firstOrNull {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } ?: values.firstOrNull {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } ?: values.firstOrNull {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } ?: values.firstOrNull()
    }

    private fun buildSnapshot(caps: NetworkCapabilities?): PhysicalNetworkSnapshot {
        if (caps == null) return PhysicalNetworkSnapshot()

        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> resolveCellularType()
            else -> NetworkType.OFFLINE
        }

        val signalBars = resolveSignalBars(caps, type)
        val downMbps = (caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)) / 1000.0
        val upMbps = (caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)) / 1000.0

        val base = PhysicalNetworkSnapshot(
            isConnected = type != NetworkType.OFFLINE,
            networkType = type,
            networkTypeLabel = type.label,
            signalBars = signalBars,
            linkDownstreamMbps = downMbps,
            linkUpstreamMbps = upMbps
        )
        return if (type == NetworkType.WIFI) enrichWithLiveWifiInfo(base, caps) else base
    }

    private fun createNetworkCallback(
        onUpdated: (Network, NetworkCapabilities) -> Unit,
        onAvailableNetwork: (Network) -> Unit,
        onRemoved: (Network) -> Unit,
        onNone: () -> Unit
    ): ConnectivityManager.NetworkCallback {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) = onAvailableNetwork(network)
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) =
                    onUpdated(network, caps)
                override fun onLost(network: Network) = onRemoved(network)
                override fun onUnavailable() = onNone()
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onAvailableNetwork(network)
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) =
                    onUpdated(network, caps)
                override fun onLost(network: Network) = onRemoved(network)
                override fun onUnavailable() = onNone()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun enrichWithLiveWifiInfo(
        base: PhysicalNetworkSnapshot,
        caps: NetworkCapabilities?
    ): PhysicalNetworkSnapshot {
        val transportWifi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps?.transportInfo as? WifiInfo
        } else {
            null
        }
        val managerWifi = try {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_WIFI_STATE
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                wifiManager?.connectionInfo
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }

        val wifi = when {
            transportWifi != null && transportWifi.linkSpeed > 0 -> transportWifi
            managerWifi != null -> managerWifi
            else -> transportWifi
        } ?: return base

        val rxMbps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && wifi.rxLinkSpeedMbps > 0) {
            wifi.rxLinkSpeedMbps.toDouble()
        } else if (wifi.linkSpeed > 0) {
            wifi.linkSpeed.toDouble()
        } else {
            base.linkDownstreamMbps
        }

        val txMbps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && wifi.txLinkSpeedMbps > 0) {
            wifi.txLinkSpeedMbps.toDouble()
        } else if (wifi.linkSpeed > 0) {
            wifi.linkSpeed.toDouble()
        } else {
            base.linkUpstreamMbps
        }

        val bandLabel = when (wifi.frequency) {
            in 5925..7125 -> "Wi-Fi 6 GHz"
            in 4900..5900 -> "Wi-Fi 5 GHz"
            in 2400..2500 -> "Wi-Fi 2.4 GHz"
            else -> base.networkTypeLabel
        }

        val rssi = wifi.rssi
        val bars = if (rssi != Int.MIN_VALUE && rssi > -127) rssiToBars(rssi) else base.signalBars

        return base.copy(
            networkTypeLabel = bandLabel,
            signalBars = bars,
            linkDownstreamMbps = rxMbps,
            linkUpstreamMbps = txMbps
        )
    }

    @Suppress("DEPRECATION")
    private fun resolveCellularType(): NetworkType {
        val hasPhonePerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhonePerm || telephonyManager == null) {
            return NetworkType.CELLULAR
        }
        return try {
            when (telephonyManager.dataNetworkType) {
                TelephonyManager.NETWORK_TYPE_NR -> NetworkType.FIVE_G
                TelephonyManager.NETWORK_TYPE_LTE -> NetworkType.FOUR_G
                else -> NetworkType.CELLULAR
            }
        } catch (_: SecurityException) {
            NetworkType.CELLULAR
        }
    }

    private fun resolveSignalBars(caps: NetworkCapabilities, type: NetworkType): Int {
        if (type == NetworkType.ETHERNET) return 4
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val transportInfo = caps.transportInfo
            if (transportInfo is WifiInfo) {
                val rssi = transportInfo.rssi
                if (rssi != Int.MIN_VALUE && rssi > -127) {
                    return rssiToBars(rssi)
                }
            }
            val dbm = caps.signalStrength
            if (dbm != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED && dbm > -140) {
                return if (type == NetworkType.WIFI) rssiToBars(dbm) else cellularDbmToBars(dbm)
            }
        }
        return if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) 3 else 2
    }

    private fun rssiToBars(rssi: Int): Int = when {
        rssi >= -55 -> 4
        rssi >= -67 -> 3
        rssi >= -78 -> 2
        rssi >= -90 -> 1
        else -> 1
    }

    private fun cellularDbmToBars(dbm: Int): Int = when {
        dbm >= -85 -> 4
        dbm >= -98 -> 3
        dbm >= -110 -> 2
        else -> 1
    }

    private fun observeThroughput(enabledFlow: Flow<Boolean>): Flow<ThroughputSample> {
        return combine(enabledFlow, tickerFlow()) { enabled, sample ->
            if (enabled) sample else ThroughputSample()
        }
    }

    private fun tickerFlow(): Flow<ThroughputSample> = flow {
        var prevRx = TrafficStats.getTotalRxBytes()
        var prevTx = TrafficStats.getTotalTxBytes()
        var prevTime = SystemClock.elapsedRealtime()
        emit(ThroughputSample())

        while (true) {
            delay(1_000L)
            val nowRx = TrafficStats.getTotalRxBytes()
            val nowTx = TrafficStats.getTotalTxBytes()
            val nowTime = SystemClock.elapsedRealtime()

            val elapsedSec = ((nowTime - prevTime).coerceAtLeast(1L)) / 1000.0
            val rxMbps = if (prevRx >= 0L && nowRx >= prevRx) {
                ((nowRx - prevRx) * 8.0 / elapsedSec) / 1_000_000.0
            } else {
                0.0
            }
            val txMbps = if (prevTx >= 0L && nowTx >= prevTx) {
                ((nowTx - prevTx) * 8.0 / elapsedSec) / 1_000_000.0
            } else {
                0.0
            }

            prevRx = nowRx
            prevTx = nowTx
            prevTime = nowTime
            emit(ThroughputSample(rxMbps = rxMbps, txMbps = txMbps))
        }
    }.flowOn(Dispatchers.IO)

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    suspend fun queryLast24hUsageInsight(): UsageDataInsight? = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission() || networkStatsManager == null) return@withContext null
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 24L * 60L * 60L * 1000L
        var fgBytes = 0L
        var bgBytes = 0L

        @Suppress("DEPRECATION")
        val transports = listOf(ConnectivityManager.TYPE_WIFI, ConnectivityManager.TYPE_MOBILE)
        for (transport in transports) {
            try {
                val stats = networkStatsManager.querySummary(transport, null, startTime, endTime)
                val bucket = NetworkStats.Bucket()
                while (stats.hasNextBucket()) {
                    stats.getNextBucket(bucket)
                    val total = bucket.rxBytes + bucket.txBytes
                    if (bucket.state == NetworkStats.Bucket.STATE_FOREGROUND) {
                        fgBytes += total
                    } else {
                        bgBytes += total
                    }
                }
                stats.close()
            } catch (_: Exception) {
            }
        }
        UsageDataInsight(foregroundBytes = fgBytes, backgroundBytes = bgBytes)
    }
}
