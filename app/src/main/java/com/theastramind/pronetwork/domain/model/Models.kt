package com.theastramind.pronetwork.domain.model

enum class NetworkType(val label: String) {
    WIFI("Wi-Fi"),
    FIVE_G("5G"),
    FOUR_G("4G LTE"),
    CELLULAR("Cellular"),
    ETHERNET("Ethernet"),
    OFFLINE("Offline")
}

data class UsageDataInsight(
    val foregroundBytes: Long,
    val backgroundBytes: Long
)

data class NetworkTelemetry(
    val isConnected: Boolean = false,
    val networkType: NetworkType = NetworkType.OFFLINE,
    val networkTypeLabel: String = NetworkType.OFFLINE.label,
    val signalBars: Int = 0,
    val linkDownstreamMbps: Double = 0.0,
    val linkUpstreamMbps: Double = 0.0,
    val measuredDownstreamMbps: Double = 0.0,
    val measuredUpstreamMbps: Double = 0.0,
    val isTrafficMonitoringActive: Boolean = true,
    val hasUsageStatsPermission: Boolean = false,
    val usageInsight: UsageDataInsight? = null
)

enum class BandPerformanceTier(val label: String) {
    ULTRA_FAST_MMWAVE("Ultra-Fast mmWave (26 GHz)"),
    HIGH_SPEED_CAPACITY("High-Speed Capacity"),
    BALANCED_MID_BAND("Balanced Mid-Band"),
    COVERAGE_LOW_BAND("Coverage Band (Lower Speed)"),
    UNKNOWN("Active Band")
}

data class CellularBandInfo(
    val hasLocationPermission: Boolean = false,
    val hasCoarseOnly: Boolean = false,
    val isDeviceLocationEnabled: Boolean = true,
    val carrierName: String = "",
    val generationLabel: String = "",
    val bandCode: String = "",
    val frequencyLabel: String = "",
    val tier: BandPerformanceTier = BandPerformanceTier.UNKNOWN,
    val rsrpDbm: Int? = null,
    val sinrDb: Int? = null,
    val isCongested: Boolean = false
) {
    val isAvailable: Boolean get() = bandCode.isNotEmpty()
    val isCoverageLowBand: Boolean get() = tier == BandPerformanceTier.COVERAGE_LOW_BAND
}

data class BandDropAlert(
    val bandCode: String,
    val frequencyLabel: String
)

data class DnsPreset(
    val id: String,
    val name: String,
    val primaryIp: String,
    val secondaryIp: String,
    val note: String = "",
    val dotHostname: String = ""
)

data class DnsSelection(
    val presetId: String = DEFAULT_DNS_ID,
    val customPrimary: String = "",
    val customSecondary: String = ""
) {
    companion object {
        const val DEFAULT_DNS_ID = "default"
        const val CUSTOM_DNS_ID = "custom"
    }
}

data class DnsBenchmarkResult(
    val presetId: String,
    val latencyMs: Int?,
    val isTimeout: Boolean
)

enum class GamingRegion(
    val label: String,
    val subLabel: String,
    val host: String
) {
    MUMBAI("Mumbai", "India West", "dynamodb.ap-south-1.amazonaws.com"),
    CHENNAI("Chennai", "South India", "southindia.blob.core.windows.net"),
    SINGAPORE("Singapore", "SEA Gaming", "dynamodb.ap-southeast-1.amazonaws.com")
}

enum class MatchReadinessLevel(val label: String) {
    TOURNAMENT_READY("Tournament Ready"),
    PLAYABLE("Playable (Moderate Jitter)"),
    UNSTABLE("Unstable Connection")
}

data class MatchReadinessResult(
    val region: GamingRegion,
    val testDnsName: String = "Phone DNS",
    val resolvedIp: String = "",
    val dnsLookupMs: Int? = null,
    val avgPingMs: Int,
    val jitterMs: Int,
    val packetLossPercent: Int,
    val level: MatchReadinessLevel,
    val successfulProbes: Int,
    val totalProbes: Int
)

enum class FloatingAlertKind {
    THERMAL,
    PING_SPIKE,
    BAND_DROP,
    OPTIMIZER_ACTIVE
}

data class FloatingAlertEvent(
    val kind: FloatingAlertKind,
    val message: String
)

data class AppEntry(
    val packageName: String,
    val label: String,
    val isGame: Boolean
) {
    val categoryLabel: String get() = if (isGame) "Game" else "App"
}

data class PriorityAppItem(
    val packageName: String,
    val label: String,
    val isGame: Boolean,
    val isEnabled: Boolean
) {
    val categoryLabel: String get() = if (isGame) "Game" else "App"
}

enum class VpnStatus {
    OFF,
    STARTING,
    ACTIVE,
    ERROR
}

data class VpnState(
    val status: VpnStatus = VpnStatus.OFF,
    val activePackages: List<String> = emptyList(),
    val activeAppNames: List<String> = emptyList(),
    val blockedPackets: Long = 0L,
    val errorMessage: String? = null
) {
    val isActive: Boolean get() = status == VpnStatus.ACTIVE
    val isBusy: Boolean get() = status == VpnStatus.STARTING
}

data class UserPreferences(
    val priorityPackages: Set<String> = emptySet(),
    val enabledPriorityPackages: Set<String> = emptySet(),
    val autoStartEnabled: Boolean = false,
    val trafficMonitoringEnabled: Boolean = true,
    val disclosureAccepted: Boolean = false,
    val dnsSelection: DnsSelection = DnsSelection(),
    val floatingAlertsEnabled: Boolean = false
)
