package com.theastramind.pronetwork.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.theastramind.pronetwork.ProNetworkApp
import com.theastramind.pronetwork.data.AppRepository
import com.theastramind.pronetwork.data.DnsRepository
import com.theastramind.pronetwork.data.IndiaBandMonitor
import com.theastramind.pronetwork.data.MatchReadinessTester
import com.theastramind.pronetwork.data.NetworkMonitor
import com.theastramind.pronetwork.data.PreferencesRepository
import com.theastramind.pronetwork.domain.model.AppEntry
import com.theastramind.pronetwork.domain.model.BandDropAlert
import com.theastramind.pronetwork.domain.model.BandPerformanceTier
import com.theastramind.pronetwork.domain.model.CellularBandInfo
import com.theastramind.pronetwork.domain.model.DnsBenchmarkResult
import com.theastramind.pronetwork.domain.model.DnsPreset
import com.theastramind.pronetwork.domain.model.DnsSelection
import com.theastramind.pronetwork.domain.model.FloatingAlertKind
import com.theastramind.pronetwork.domain.model.GamingRegion
import com.theastramind.pronetwork.domain.model.MatchReadinessResult
import com.theastramind.pronetwork.domain.model.NetworkTelemetry
import com.theastramind.pronetwork.domain.model.PriorityAppItem
import com.theastramind.pronetwork.domain.model.UsageDataInsight
import com.theastramind.pronetwork.domain.model.UserPreferences
import com.theastramind.pronetwork.domain.model.VpnState
import com.theastramind.pronetwork.domain.model.VpnStatus
import com.theastramind.pronetwork.service.FloatingAlertBus
import com.theastramind.pronetwork.service.FloatingAlertService
import com.theastramind.pronetwork.service.ProNetworkController
import com.theastramind.pronetwork.service.VpnStateHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProNetworkViewModel(
    private val appContext: Context,
    private val preferencesRepository: PreferencesRepository,
    private val appRepository: AppRepository,
    private val networkMonitor: NetworkMonitor,
    private val indiaBandMonitor: IndiaBandMonitor,
    private val dnsRepository: DnsRepository,
    private val matchReadinessTester: MatchReadinessTester,
    private val controller: ProNetworkController
) : ViewModel() {

    val vpnState: StateFlow<VpnState> = controller.vpnState

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences()
        )

    private val trafficMonitoringFlow = preferencesRepository.preferencesFlow
        .map { it.trafficMonitoringEnabled }
        .distinctUntilChanged()

    val telemetry: StateFlow<NetworkTelemetry> = networkMonitor
        .observeTelemetry(trafficMonitoringFlow)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(2_000),
            initialValue = NetworkTelemetry()
        )

    private val locationPermTrigger = MutableStateFlow(0)

    val cellularBandInfo: StateFlow<CellularBandInfo> = locationPermTrigger
        .flatMapLatest { indiaBandMonitor.observeCellularBand() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(2_000),
            initialValue = CellularBandInfo(
                hasLocationPermission = indiaBandMonitor.hasFineLocationPermission(),
                hasCoarseOnly = indiaBandMonitor.hasCoarseLocationOnly(),
                isDeviceLocationEnabled = indiaBandMonitor.isDeviceLocationEnabled()
            )
        )

    private val _bandDropAlert = MutableStateFlow<BandDropAlert?>(null)
    val bandDropAlert: StateFlow<BandDropAlert?> = _bandDropAlert.asStateFlow()

    private var lastObservedTier: BandPerformanceTier? = null

    val dnsPresets: List<DnsPreset> = dnsRepository.presets

    private val _dnsBenchmarks = MutableStateFlow<Map<String, DnsBenchmarkResult>>(emptyMap())
    val dnsBenchmarks: StateFlow<Map<String, DnsBenchmarkResult>> = _dnsBenchmarks.asStateFlow()

    private val _isBenchmarkingDns = MutableStateFlow(false)
    val isBenchmarkingDns: StateFlow<Boolean> = _isBenchmarkingDns.asStateFlow()

    private val _selectedRegion = MutableStateFlow(GamingRegion.MUMBAI)
    val selectedRegion: StateFlow<GamingRegion> = _selectedRegion.asStateFlow()

    private val _preMatchTestDns = MutableStateFlow<DnsPreset?>(null)
    val preMatchTestDns: StateFlow<DnsPreset?> = _preMatchTestDns.asStateFlow()

    private val _isTestingMatch = MutableStateFlow(false)
    val isTestingMatch: StateFlow<Boolean> = _isTestingMatch.asStateFlow()

    private val _matchTestProgress = MutableStateFlow(0f)
    val matchTestProgress: StateFlow<Float> = _matchTestProgress.asStateFlow()

    private val _matchReadinessResult = MutableStateFlow<MatchReadinessResult?>(null)
    val matchReadinessResult: StateFlow<MatchReadinessResult?> = _matchReadinessResult.asStateFlow()

    private val _installedApps = MutableStateFlow<List<AppEntry>>(emptyList())
    val installedApps: StateFlow<List<AppEntry>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _showDisclosureDialog = MutableStateFlow(false)
    val showDisclosureDialog: StateFlow<Boolean> = _showDisclosureDialog.asStateFlow()

    private val _usageInsight = MutableStateFlow<UsageDataInsight?>(null)
    val usageInsight: StateFlow<UsageDataInsight?> = _usageInsight.asStateFlow()

    private val _pendingConsentIntent = MutableSharedFlow<Intent>(extraBufferCapacity = 1)
    val pendingConsentIntent: SharedFlow<Intent> = _pendingConsentIntent.asSharedFlow()

    private val _uiMessage = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val uiMessage: SharedFlow<String> = _uiMessage.asSharedFlow()

    val priorityAppItems: StateFlow<List<PriorityAppItem>> = combine(
        preferences,
        _installedApps
    ) { prefs, apps ->
        val appByPkg = apps.associateBy { it.packageName }
        prefs.priorityPackages.mapNotNull { pkg ->
            val entry = appByPkg[pkg]
            if (entry != null) {
                PriorityAppItem(
                    packageName = entry.packageName,
                    label = entry.label,
                    isGame = entry.isGame,
                    isEnabled = pkg in prefs.enabledPriorityPackages
                )
            } else if (apps.isEmpty()) {
                val label = appRepository.resolveAppLabels(listOf(pkg)).firstOrNull() ?: pkg
                PriorityAppItem(
                    packageName = pkg,
                    label = label,
                    isGame = false,
                    isEnabled = pkg in prefs.enabledPriorityPackages
                )
            } else {
                null
            }
        }.sortedWith(compareByDescending<PriorityAppItem> { it.isEnabled }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private var autoStartAttempted = false
    private var matchTestJob: Job? = null

    init {
        refreshInstalledApps()
        maybeAutoStartOnLaunch()
        observeBandDrops()
        syncFloatingAlertsOnStart()
    }

    private fun syncFloatingAlertsOnStart() {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            FloatingAlertService.syncServiceState(appContext, prefs.floatingAlertsEnabled)
        }
    }

    private fun observeBandDrops() {
        viewModelScope.launch {
            combine(vpnState, cellularBandInfo, preferences) { vpn, band, prefs ->
                Triple(vpn, band, prefs.floatingAlertsEnabled)
            }.collect { (vpn, band, floatingEnabled) ->
                if (!vpn.isActive) {
                    _bandDropAlert.value = null
                    lastObservedTier = if (band.isAvailable) band.tier else null
                    return@collect
                }
                if (!band.isAvailable) return@collect

                val prev = lastObservedTier
                val isHigherTier = band.tier == BandPerformanceTier.ULTRA_FAST_MMWAVE ||
                    band.tier == BandPerformanceTier.HIGH_SPEED_CAPACITY ||
                    band.tier == BandPerformanceTier.BALANCED_MID_BAND

                if (isHigherTier) {
                    _bandDropAlert.value = null
                    lastObservedTier = band.tier
                } else if (band.isCoverageLowBand) {
                    val droppedFromFaster = prev == BandPerformanceTier.ULTRA_FAST_MMWAVE ||
                        prev == BandPerformanceTier.HIGH_SPEED_CAPACITY ||
                        prev == BandPerformanceTier.BALANCED_MID_BAND
                    if (droppedFromFaster) {
                        _bandDropAlert.value = BandDropAlert(
                            bandCode = band.bandCode,
                            frequencyLabel = band.frequencyLabel
                        )
                        if (floatingEnabled) {
                            FloatingAlertBus.post(
                                FloatingAlertKind.BAND_DROP,
                                "Band Dropped to ${band.frequencyLabel} (${band.bandCode}) • Lower Speed"
                            )
                        }
                    }
                    lastObservedTier = BandPerformanceTier.COVERAGE_LOW_BAND
                }
            }
        }
    }

    fun dismissBandDropAlert() {
        _bandDropAlert.value = null
    }

    fun onLocationPermissionChanged() {
        locationPermTrigger.value += 1
    }

    fun getDnsDisplayName(selection: DnsSelection): String = dnsRepository.getDisplayName(selection)

    fun getDotHostname(selection: DnsSelection): String? = dnsRepository.getDotHostname(selection)

    fun selectPreMatchTestDns(preset: DnsPreset?) {
        _preMatchTestDns.value = if (preset?.id == DnsSelection.DEFAULT_DNS_ID) null else preset
    }

    fun selectDns(selection: DnsSelection) {
        viewModelScope.launch {
            preferencesRepository.setDnsSelection(selection)
            controller.refreshRulesIfActive()
            _uiMessage.tryEmit("DNS updated: ${dnsRepository.getDisplayName(selection)}")
        }
    }

    fun runDnsBenchmark() {
        if (_isBenchmarkingDns.value) return
        viewModelScope.launch {
            _isBenchmarkingDns.value = true
            val currentSelection = preferencesRepository.getSnapshot().dnsSelection
            val results = dnsRepository.benchmarkAll(currentSelection)
            _dnsBenchmarks.value = results
            _isBenchmarkingDns.value = false
        }
    }

    fun selectRegion(region: GamingRegion) {
        _selectedRegion.value = region
    }

    fun runMatchReadinessTest() {
        if (_isTestingMatch.value) return
        matchTestJob = viewModelScope.launch {
            _isTestingMatch.value = true
            _matchTestProgress.value = 0f
            val region = _selectedRegion.value
            val testDns = _preMatchTestDns.value
            val result = matchReadinessTester.runBurstTest(
                region = region,
                testDnsPreset = testDns
            ) { completed, total ->
                _matchTestProgress.value = completed / total.toFloat()
            }
            _matchReadinessResult.value = result
            _isTestingMatch.value = false

            if (preferences.value.floatingAlertsEnabled && (result.jitterMs > 35 || result.packetLossPercent > 0)) {
                FloatingAlertBus.post(
                    FloatingAlertKind.PING_SPIKE,
                    "Ping Spike • ${result.jitterMs} ms Jitter Detected"
                )
            }
        }
    }

    fun setFloatingAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFloatingAlertsEnabled(enabled)
            FloatingAlertService.syncServiceState(appContext, enabled)
            if (enabled && android.provider.Settings.canDrawOverlays(appContext)) {
                FloatingAlertBus.post(
                    FloatingAlertKind.OPTIMIZER_ACTIVE,
                    "Ghost Alerts Active • Touch Pass-Through ON"
                )
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            _installedApps.value = appRepository.getLaunchableApps()
            _isLoadingApps.value = false
        }
    }

    private fun maybeAutoStartOnLaunch() {
        if (autoStartAttempted) return
        autoStartAttempted = true
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            if (prefs.autoStartEnabled &&
                prefs.disclosureAccepted &&
                prefs.enabledPriorityPackages.isNotEmpty() &&
                !VpnStateHolder.isServiceRunning.get() &&
                controller.prepareVpn() == null
            ) {
                controller.startOptimization()
            }
        }
    }

    fun handleExternalStartRequest() {
        viewModelScope.launch {
            if (!VpnStateHolder.isServiceRunning.get()) {
                val prefs = preferencesRepository.getSnapshot()
                if (!prefs.disclosureAccepted) {
                    _showDisclosureDialog.value = true
                } else {
                    proceedWithVpnStart()
                }
            }
        }
    }

    fun onPowerButtonClicked() {
        val current = vpnState.value
        if (current.isActive || current.isBusy) {
            controller.stopOptimization()
            return
        }

        viewModelScope.launch {
            val prefs = preferencesRepository.getSnapshot()
            if (!prefs.disclosureAccepted) {
                _showDisclosureDialog.value = true
            } else {
                proceedWithVpnStart()
            }
        }
    }

    fun onDisclosureAccepted() {
        _showDisclosureDialog.value = false
        viewModelScope.launch {
            preferencesRepository.setDisclosureAccepted(true)
            proceedWithVpnStart()
        }
    }

    fun onDisclosureDismissed() {
        _showDisclosureDialog.value = false
    }

    private fun proceedWithVpnStart() {
        val consentIntent = controller.prepareVpn()
        if (consentIntent != null) {
            _pendingConsentIntent.tryEmit(consentIntent)
        } else {
            controller.startOptimization()
        }
    }

    fun onVpnConsentResult(granted: Boolean) {
        if (granted) {
            controller.startOptimization()
        } else {
            VpnStateHolder.update(
                VpnState(
                    status = VpnStatus.ERROR,
                    errorMessage = "VPN consent was cancelled. Local firewall needs permission to filter background traffic."
                )
            )
        }
    }

    fun clearVpnError() {
        controller.clearError()
    }

    fun togglePriorityAppEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPriorityAppEnabled(packageName, enabled)
            controller.refreshRulesIfActive()
        }
    }

    fun removePriorityApp(packageName: String) {
        viewModelScope.launch {
            preferencesRepository.removePriorityApp(packageName)
            controller.refreshRulesIfActive()
        }
    }

    fun savePrioritySelection(selectedPackages: Set<String>) {
        viewModelScope.launch {
            preferencesRepository.savePrioritySelection(selectedPackages)
            controller.refreshRulesIfActive()
            _uiMessage.tryEmit("Updated priority applications (${selectedPackages.size})")
        }
    }

    fun clearAllPriorityApps() {
        viewModelScope.launch {
            preferencesRepository.clearPriorityApps()
            controller.refreshRulesIfActive()
            _uiMessage.tryEmit("Cleared priority applications")
        }
    }

    fun setAutoStartEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoStartEnabled(enabled)
        }
    }

    fun setTrafficMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setTrafficMonitoringEnabled(enabled)
        }
    }

    fun refreshUsageInsight() {
        viewModelScope.launch {
            _usageInsight.value = networkMonitor.queryLast24hUsageInsight()
        }
    }

    fun hasUsageStatsPermission(): Boolean = networkMonitor.hasUsageStatsPermission()

    suspend fun loadAppIcon(packageName: String): ImageBitmap? = appRepository.getAppIcon(packageName)

    class Factory(private val app: ProNetworkApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ProNetworkViewModel(
                appContext = app.applicationContext,
                preferencesRepository = app.preferencesRepository,
                appRepository = app.appRepository,
                networkMonitor = app.networkMonitor,
                indiaBandMonitor = app.indiaBandMonitor,
                dnsRepository = app.dnsRepository,
                matchReadinessTester = app.matchReadinessTester,
                controller = app.controller
            ) as T
        }
    }
}
