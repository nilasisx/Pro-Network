package com.theastramind.pronetwork

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.theastramind.pronetwork.service.ProTileService
import com.theastramind.pronetwork.ui.components.DnsSelectorSheet
import com.theastramind.pronetwork.ui.components.ProNetworkBackground
import com.theastramind.pronetwork.ui.screens.AppSelectionScreen
import com.theastramind.pronetwork.ui.screens.DashboardScreen
import com.theastramind.pronetwork.ui.screens.SettingsScreen
import com.theastramind.pronetwork.ui.theme.ProNetworkTheme
import com.theastramind.pronetwork.ui.viewmodel.ProNetworkViewModel

private enum class ProScreen {
    DASHBOARD,
    APP_SELECTION,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    private val viewModel: ProNetworkViewModel by viewModels {
        ProNetworkViewModel.Factory(application as ProNetworkApp)
    }

    private val vpnConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val granted = result.resultCode == RESULT_OK
        if (granted) {
            requestNotificationPermissionIfNeeded()
        }
        viewModel.onVpnConsentResult(granted)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private var lastLocationLaunchMs: Long = 0L

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onLocationPermissionChanged()
        if (!fineGranted) {
            val elapsed = SystemClock.elapsedRealtime() - lastLocationLaunchMs
            if (elapsed < 350L || !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
                openAppLocationSettings()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        handleIntentExtras(intent)

        setContent {
            ProNetworkTheme {
                val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
                val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
                val cellularBandInfo by viewModel.cellularBandInfo.collectAsStateWithLifecycle()
                val bandDropAlert by viewModel.bandDropAlert.collectAsStateWithLifecycle()
                val preferences by viewModel.preferences.collectAsStateWithLifecycle()
                val priorityApps by viewModel.priorityAppItems.collectAsStateWithLifecycle()
                val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
                val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
                val showDisclosure by viewModel.showDisclosureDialog.collectAsStateWithLifecycle()
                val usageInsight by viewModel.usageInsight.collectAsStateWithLifecycle()
                val dnsBenchmarks by viewModel.dnsBenchmarks.collectAsStateWithLifecycle()
                val isBenchmarkingDns by viewModel.isBenchmarkingDns.collectAsStateWithLifecycle()
                val selectedRegion by viewModel.selectedRegion.collectAsStateWithLifecycle()
                val preMatchTestDns by viewModel.preMatchTestDns.collectAsStateWithLifecycle()
                val isTestingMatch by viewModel.isTestingMatch.collectAsStateWithLifecycle()
                val matchTestProgress by viewModel.matchTestProgress.collectAsStateWithLifecycle()
                val matchReadinessResult by viewModel.matchReadinessResult.collectAsStateWithLifecycle()

                var currentScreen by remember { mutableStateOf(ProScreen.DASHBOARD) }
                var showDnsSheet by remember { mutableStateOf(false) }
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    viewModel.pendingConsentIntent.collect { consentIntent ->
                        vpnConsentLauncher.launch(consentIntent)
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.uiMessage.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                BackHandler(enabled = currentScreen != ProScreen.DASHBOARD) {
                    currentScreen = ProScreen.DASHBOARD
                }

                ProNetworkBackground(
                    isActive = vpnState.isActive,
                    modifier = Modifier.fillMaxSize()
                ) {
                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "screen_nav"
                    ) { screen ->
                        when (screen) {
                            ProScreen.DASHBOARD -> {
                                DashboardScreen(
                                    vpnState = vpnState,
                                    telemetry = telemetry,
                                    cellularBandInfo = cellularBandInfo,
                                    bandDropAlert = bandDropAlert,
                                    priorityApps = priorityApps,
                                    dnsSelection = preferences.dnsSelection,
                                    dnsDisplayName = viewModel.getDnsDisplayName(preferences.dnsSelection),
                                    dotHostname = viewModel.getDotHostname(preferences.dnsSelection),
                                    dnsPresets = viewModel.dnsPresets,
                                    preMatchTestDns = preMatchTestDns,
                                    selectedRegion = selectedRegion,
                                    isTestingMatch = isTestingMatch,
                                    matchTestProgress = matchTestProgress,
                                    matchReadinessResult = matchReadinessResult,
                                    showDisclosureDialog = showDisclosure,
                                    onPowerClick = {
                                        if (!vpnState.isActive) {
                                            requestNotificationPermissionIfNeeded()
                                        }
                                        viewModel.onPowerButtonClicked()
                                    },
                                    onOpenSettings = { currentScreen = ProScreen.SETTINGS },
                                    onOpenAppSelector = {
                                        viewModel.refreshInstalledApps()
                                        currentScreen = ProScreen.APP_SELECTION
                                    },
                                    onOpenDnsSelector = { showDnsSheet = true },
                                    onApplyPrivateDns = ::copyAndOpenPrivateDns,
                                    onSelectPreMatchDns = viewModel::selectPreMatchTestDns,
                                    onSelectRegion = viewModel::selectRegion,
                                    onRunMatchTest = viewModel::runMatchReadinessTest,
                                    onToggleAppEnabled = viewModel::togglePriorityAppEnabled,
                                    onRemoveApp = viewModel::removePriorityApp,
                                    onDisclosureAccept = viewModel::onDisclosureAccepted,
                                    onDisclosureDismiss = viewModel::onDisclosureDismissed,
                                    onDismissError = viewModel::clearVpnError,
                                    onRequestLocationPermission = ::requestLocationPermissions,
                                    onOpenDeviceLocationSettings = ::openDeviceLocationSettings,
                                    onDismissBandDropAlert = viewModel::dismissBandDropAlert,
                                    onRefreshMobileDataPanel = ::openInternetConnectivityPanel,
                                    loadAppIcon = viewModel::loadAppIcon
                                )
                            }

                            ProScreen.APP_SELECTION -> {
                                AppSelectionScreen(
                                    installedApps = installedApps,
                                    isLoading = isLoadingApps,
                                    initialSelectedPackages = preferences.priorityPackages,
                                    onSaveSelection = { selected ->
                                        viewModel.savePrioritySelection(selected)
                                        currentScreen = ProScreen.DASHBOARD
                                    },
                                    onBack = { currentScreen = ProScreen.DASHBOARD },
                                    loadAppIcon = viewModel::loadAppIcon
                                )
                            }

                            ProScreen.SETTINGS -> {
                                SettingsScreen(
                                    preferences = preferences,
                                    dnsDisplayName = viewModel.getDnsDisplayName(preferences.dnsSelection),
                                    usageInsight = usageInsight,
                                    hasUsageStatsPermission = viewModel::hasUsageStatsPermission,
                                    onRefreshUsageInsight = viewModel::refreshUsageInsight,
                                    onAutoStartToggle = viewModel::setAutoStartEnabled,
                                    onTrafficMonitoringToggle = viewModel::setTrafficMonitoringEnabled,
                                    onFloatingAlertsToggle = viewModel::setFloatingAlertsEnabled,
                                    onOpenDnsSelector = { showDnsSheet = true },
                                    onManageAppsClick = {
                                        viewModel.refreshInstalledApps()
                                        currentScreen = ProScreen.APP_SELECTION
                                    },
                                    onClearPriorityApps = viewModel::clearAllPriorityApps,
                                    onBack = { currentScreen = ProScreen.DASHBOARD }
                                )
                            }
                        }
                    }

                    if (showDnsSheet) {
                        DnsSelectorSheet(
                            presets = viewModel.dnsPresets,
                            currentSelection = preferences.dnsSelection,
                            benchmarks = dnsBenchmarks,
                            isBenchmarking = isBenchmarkingDns,
                            onRunBenchmark = viewModel::runDnsBenchmark,
                            onSelectDns = viewModel::selectDns,
                            onApplyPrivateDns = { hostname ->
                                showDnsSheet = false
                                copyAndOpenPrivateDns(hostname)
                            },
                            onDismiss = { showDnsSheet = false }
                        )
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        SnackbarHost(hostState = snackbarHostState)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    override fun onResume() {
        super.onResume()
        ProTileService.requestTileUpdate(this)
        viewModel.onLocationPermissionChanged()
    }

    private fun requestLocationPermissions() {
        lastLocationLaunchMs = SystemClock.elapsedRealtime()
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun openAppLocationSettings() {
        try {
            Toast.makeText(
                this,
                "Set Location permission to Allow + Precise",
                Toast.LENGTH_LONG
            ).show()
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun openDeviceLocationSettings() {
        try {
            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        } catch (_: Exception) {
        }
    }

    private fun copyAndOpenPrivateDns(dotHostname: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Private DNS", dotHostname))
        Toast.makeText(
            this,
            "Copied $dotHostname — Tap Private DNS, paste & Save",
            Toast.LENGTH_LONG
        ).show()
        try {
            startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    private fun openInternetConnectivityPanel() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startActivity(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
            } else {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            }
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    private fun handleIntentExtras(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_REQUEST_VPN_START, false) == true) {
            intent.removeExtra(EXTRA_REQUEST_VPN_START)
            viewModel.handleExternalStartRequest()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    companion object {
        const val EXTRA_REQUEST_VPN_START = "extra_request_vpn_start"
    }
}
