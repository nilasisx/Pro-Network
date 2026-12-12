package com.theastramind.pronetwork.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theastramind.pronetwork.domain.model.BandDropAlert
import com.theastramind.pronetwork.domain.model.BandPerformanceTier
import com.theastramind.pronetwork.domain.model.CellularBandInfo
import com.theastramind.pronetwork.domain.model.DnsPreset
import com.theastramind.pronetwork.domain.model.DnsSelection
import com.theastramind.pronetwork.domain.model.GamingRegion
import com.theastramind.pronetwork.domain.model.MatchReadinessLevel
import com.theastramind.pronetwork.domain.model.MatchReadinessResult
import com.theastramind.pronetwork.domain.model.NetworkTelemetry
import com.theastramind.pronetwork.domain.model.PriorityAppItem
import com.theastramind.pronetwork.domain.model.VpnState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.theastramind.pronetwork.ui.components.AppIconImage
import com.theastramind.pronetwork.ui.components.CloseCrossIcon
import com.theastramind.pronetwork.ui.components.GlassCard
import com.theastramind.pronetwork.ui.components.LightningBoltIcon
import com.theastramind.pronetwork.ui.components.PowerIcon
import com.theastramind.pronetwork.ui.components.ProNetworkEmblem
import com.theastramind.pronetwork.ui.components.SettingsGearIcon
import com.theastramind.pronetwork.ui.components.SignalStrengthBars
import com.theastramind.pronetwork.ui.components.SpeedometerIcon
import com.theastramind.pronetwork.ui.components.StabilityNodeIcon
import com.theastramind.pronetwork.ui.theme.ProColors
import java.util.Locale

@Composable
fun DashboardScreen(
    vpnState: VpnState,
    telemetry: NetworkTelemetry,
    cellularBandInfo: CellularBandInfo,
    bandDropAlert: BandDropAlert?,
    priorityApps: List<PriorityAppItem>,
    dnsSelection: DnsSelection,
    dnsDisplayName: String,
    dotHostname: String?,
    dnsPresets: List<DnsPreset>,
    preMatchTestDns: DnsPreset?,
    selectedRegion: GamingRegion,
    isTestingMatch: Boolean,
    matchTestProgress: Float,
    matchReadinessResult: MatchReadinessResult?,
    showDisclosureDialog: Boolean,
    onPowerClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAppSelector: () -> Unit,
    onOpenDnsSelector: () -> Unit,
    onApplyPrivateDns: (String) -> Unit,
    onSelectPreMatchDns: (DnsPreset?) -> Unit,
    onSelectRegion: (GamingRegion) -> Unit,
    onRunMatchTest: () -> Unit,
    onToggleAppEnabled: (String, Boolean) -> Unit,
    onRemoveApp: (String) -> Unit,
    onDisclosureAccept: () -> Unit,
    onDisclosureDismiss: () -> Unit,
    onDismissError: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenDeviceLocationSettings: () -> Unit,
    onDismissBandDropAlert: () -> Unit,
    onRefreshMobileDataPanel: () -> Unit,
    loadAppIcon: suspend (String) -> ImageBitmap?
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // A. Header
        DashboardHeader(onOpenSettings = onOpenSettings)

        Spacer(modifier = Modifier.height(14.dp))

        // Optional error banner
        AnimatedVisibility(visible = vpnState.errorMessage != null) {
            vpnState.errorMessage?.let { msg ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    cornerRadius = 16.dp,
                    onClick = onDismissError
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            color = ProColors.ErrorRed,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        CloseCrossIcon(
                            color = ProColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // B. Main Power Button (Hero Element)
        HeroPowerButton(
            vpnState = vpnState,
            enabledAppsCount = priorityApps.count { it.isEnabled },
            onClick = onPowerClick
        )

        Spacer(modifier = Modifier.height(14.dp))

        // C. Network Status Strip + India Live Band & Signal Analyzer
        NetworkStatusStrip(
            telemetry = telemetry,
            cellularBandInfo = cellularBandInfo,
            onRequestLocationPermission = onRequestLocationPermission,
            onOpenDeviceLocationSettings = onOpenDeviceLocationSettings
        )

        // Smart Band-Drop Alert Banner (Optimizer ON + dropped to low-frequency Coverage Band)
        AnimatedVisibility(visible = vpnState.isActive && bandDropAlert != null) {
            bandDropAlert?.let { alert ->
                SmartBandDropAlertBanner(
                    alert = alert,
                    onRefreshData = onRefreshMobileDataPanel,
                    onDismiss = onDismissBandDropAlert
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // D. Priority Applications Card
        PriorityApplicationsCard(
            priorityApps = priorityApps,
            onAddClick = onOpenAppSelector,
            onToggleApp = onToggleAppEnabled,
            onRemoveApp = onRemoveApp,
            loadAppIcon = loadAppIcon
        )

        Spacer(modifier = Modifier.height(14.dp))

        // E. Optimization Information Row
        OptimizationInfoRow(
            isActive = vpnState.isActive,
            telemetry = telemetry
        )

        Spacer(modifier = Modifier.height(14.dp))

        // F. Gaming DNS Selector Card
        GamingDnsCard(
            dnsSelection = dnsSelection,
            dnsDisplayName = dnsDisplayName,
            dotHostname = dotHostname,
            onOpenDnsSelector = onOpenDnsSelector,
            onApplyPrivateDns = onApplyPrivateDns
        )

        Spacer(modifier = Modifier.height(14.dp))

        // G. Pre-Match Regional Ping, Jitter & Packet Loss Tester
        PreMatchNetworkCheckCard(
            dnsPresets = dnsPresets,
            preMatchTestDns = preMatchTestDns,
            selectedRegion = selectedRegion,
            isTesting = isTestingMatch,
            progress = matchTestProgress,
            result = matchReadinessResult,
            onSelectPreMatchDns = onSelectPreMatchDns,
            onSelectRegion = onSelectRegion,
            onRunTest = onRunMatchTest
        )

        Spacer(modifier = Modifier.height(14.dp))

        // H. Minimal Footer
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 6.dp)
        ) {
            Text(
                text = "Play Smooth. Stay Ahead.",
                color = ProColors.TextPrimary.copy(alpha = 0.78f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Developed by Nilasis Khanra",
                color = ProColors.TextSecondary.copy(alpha = 0.72f),
                fontSize = 10.sp
            )
        }
    }

    if (showDisclosureDialog) {
        VpnDisclosureDialog(
            onAccept = onDisclosureAccept,
            onDismiss = onDisclosureDismiss
        )
    }
}

@Composable
private fun DashboardHeader(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProNetworkEmblem(modifier = Modifier.size(40.dp))

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            val brandTitle = buildAnnotatedString {
                withStyle(SpanStyle(color = ProColors.TextPrimary, fontWeight = FontWeight.Bold)) {
                    append("Pro ")
                }
                withStyle(
                    SpanStyle(
                        brush = Brush.horizontalGradient(
                            colors = listOf(ProColors.ElectricPurple, ProColors.NeonBlue)
                        ),
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append("Network")
                }
            }
            Text(
                text = brandTitle,
                style = TextStyle(fontSize = 21.sp, letterSpacing = 0.3.sp)
            )
            Text(
                text = "by The AstraMind",
                color = ProColors.TextSecondary,
                fontSize = 11.sp
            )
        }

        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(ProColors.DarkBlue.copy(alpha = 0.75f))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.18f), ProColors.NeonBlue.copy(alpha = 0.25f))
                    ),
                    shape = CircleShape
                )
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
        ) {
            SettingsGearIcon(
                color = ProColors.TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HeroPowerButton(
    vpnState: VpnState,
    enabledAppsCount: Int,
    onClick: () -> Unit
) {
    val isActive = vpnState.isActive
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.93f
            isActive -> 1.03f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "power_btn_scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "power_pulse")
    val pulseFactor by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.38f,
        targetValue = 0.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val statusColor by animateColorAsState(
        targetValue = if (isActive) ProColors.NeonGreen else ProColors.TextSecondary,
        animationSpec = tween(300),
        label = "status_text_color"
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(206.dp),
            contentAlignment = Alignment.Center
        ) {
            // Concentric outer rings + pulsing neon aura
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val activeBoost = if (isActive) pulseFactor else 1f
                val auraAlpha = if (isActive) pulseAlpha else 0.10f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ProColors.ElectricPurple.copy(alpha = auraAlpha),
                            ProColors.NeonBlue.copy(alpha = auraAlpha * 0.55f),
                            Color.Transparent
                        )
                    ),
                    radius = radius * activeBoost
                )

                drawCircle(
                    color = if (isActive) {
                        ProColors.NeonBlue.copy(alpha = 0.32f)
                    } else {
                        ProColors.SoftViolet.copy(alpha = 0.14f)
                    },
                    radius = radius * 0.90f,
                    style = Stroke(width = 1.4.dp.toPx())
                )

                drawCircle(
                    color = if (isActive) {
                        ProColors.ElectricPurple.copy(alpha = 0.45f)
                    } else {
                        Color.White.copy(alpha = 0.10f)
                    },
                    radius = radius * 0.82f,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Main circular glass orb (168.dp)
            val borderColors = if (isActive) {
                listOf(ProColors.ElectricPurple, ProColors.NeonBlue, ProColors.NeonGreen.copy(alpha = 0.85f))
            } else {
                listOf(
                    ProColors.ElectricPurple.copy(alpha = 0.55f),
                    ProColors.NeonBlue.copy(alpha = 0.45f)
                )
            }

            Box(
                modifier = Modifier
                    .size(164.dp)
                    .scale(pressScale)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = if (isActive) {
                                listOf(
                                    ProColors.ElectricPurple.copy(alpha = 0.34f),
                                    ProColors.DarkBlue.copy(alpha = 0.92f)
                                )
                            } else {
                                listOf(
                                    ProColors.DarkBlue.copy(alpha = 0.88f),
                                    ProColors.DeepNavy.copy(alpha = 0.95f)
                                )
                            }
                        )
                    )
                    .border(
                        width = if (isActive) 2.5.dp else 1.8.dp,
                        brush = Brush.linearGradient(borderColors),
                        shape = CircleShape
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClick()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                PowerIcon(
                    color = if (isActive) ProColors.TextPrimary else ProColors.TextPrimary.copy(alpha = 0.86f),
                    modifier = Modifier.size(62.dp)
                )
            }
        }

        Text(
            text = when {
                vpnState.isBusy -> "Starting Firewall..."
                isActive -> "Optimizer Active"
                else -> "Optimizer Off"
            },
            color = statusColor,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(6.dp))

        if (isActive) {
            val pillLabel = when {
                vpnState.activeAppNames.isEmpty() -> "Background Blocked • System Safe"
                vpnState.activeAppNames.size == 1 -> "Prioritizing: ${vpnState.activeAppNames.first()}"
                else -> "Prioritizing: ${vpnState.activeAppNames.first()} + ${vpnState.activeAppNames.size - 1}"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(ProColors.NeonGreen.copy(alpha = 0.14f))
                    .border(1.dp, ProColors.NeonGreen.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = pillLabel,
                    color = ProColors.NeonGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text = if (enabledAppsCount > 0) {
                    "$enabledAppsCount priority ${if (enabledAppsCount == 1) "app" else "apps"} ready"
                } else {
                    "Tap power to start local firewall"
                },
                color = ProColors.TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun NetworkStatusStrip(
    telemetry: NetworkTelemetry,
    cellularBandInfo: CellularBandInfo,
    onRequestLocationPermission: () -> Unit,
    onOpenDeviceLocationSettings: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Network Type + Status Dot
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (telemetry.isConnected) ProColors.NeonGreen else ProColors.ErrorRed)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = telemetry.networkTypeLabel,
                            color = ProColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (telemetry.isConnected) "Connected" else "Offline",
                            color = if (telemetry.isConnected) ProColors.NeonGreen else ProColors.ErrorRed,
                            fontSize = 10.sp
                        )
                    }
                }

                // Link Capacity / Live Speed
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val speedText = when {
                        !telemetry.isConnected -> "0.0 Mbps"
                        telemetry.isTrafficMonitoringActive && telemetry.measuredDownstreamMbps >= 0.05 ->
                            formatRateMbps(telemetry.measuredDownstreamMbps, decimals = 1)
                        telemetry.linkDownstreamMbps > 0.0 ->
                            "Link ${formatRateMbps(telemetry.linkDownstreamMbps, decimals = 0)}"
                        else -> "0.0 Mbps"
                    }
                    Text(
                        text = speedText,
                        color = ProColors.NeonBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (telemetry.isTrafficMonitoringActive && telemetry.measuredDownstreamMbps >= 0.05) {
                            "Live Throughput"
                        } else {
                            "Hardware Link Est."
                        },
                        color = ProColors.TextSecondary,
                        fontSize = 10.sp
                    )
                }

                // Signal Strength Bars
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SignalStrengthBars(
                        bars = telemetry.signalBars,
                        isConnected = telemetry.isConnected,
                        modifier = Modifier.size(width = 22.dp, height = 16.dp)
                    )
                }
            }

            // Divider + India Live Band & Signal Analyzer
            Spacer(modifier = Modifier.height(9.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )
            Spacer(modifier = Modifier.height(9.dp))

            if (!cellularBandInfo.hasLocationPermission) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (cellularBandInfo.hasCoarseOnly) {
                            "Precise Location needed (currently Approximate) to read 4G/5G band & SINR"
                        } else {
                            "Grant Precise Location to analyze live 4G/5G band & SINR"
                        },
                        color = ProColors.TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ProColors.NeonBlue.copy(alpha = 0.18f))
                            .border(1.dp, ProColors.NeonBlue.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onRequestLocationPermission)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (cellularBandInfo.hasCoarseOnly) "Set Precise" else "Enable",
                            color = ProColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else if (!cellularBandInfo.isDeviceLocationEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Turn on Device Location (GPS) to read live 4G/5G band & SINR",
                        color = ProColors.SoftAmber,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ProColors.SoftAmber.copy(alpha = 0.20f))
                            .border(1.dp, ProColors.SoftAmber.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenDeviceLocationSettings)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Location On",
                            color = ProColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else if (cellularBandInfo.isAvailable) {
                val tierColor = when (cellularBandInfo.tier) {
                    BandPerformanceTier.ULTRA_FAST_MMWAVE,
                    BandPerformanceTier.HIGH_SPEED_CAPACITY -> ProColors.NeonGreen
                    BandPerformanceTier.BALANCED_MID_BAND -> ProColors.NeonBlue
                    BandPerformanceTier.COVERAGE_LOW_BAND -> ProColors.SoftAmber
                    BandPerformanceTier.UNKNOWN -> ProColors.SoftViolet
                }

                val carrierPrefix = buildString {
                    if (cellularBandInfo.carrierName.isNotEmpty()) {
                        append(cellularBandInfo.carrierName)
                        append(" ")
                    }
                    if (cellularBandInfo.generationLabel.isNotEmpty()) {
                        append(cellularBandInfo.generationLabel)
                        append(" • ")
                    }
                    append(cellularBandInfo.bandCode)
                    if (cellularBandInfo.frequencyLabel.isNotEmpty() && cellularBandInfo.frequencyLabel != "-- MHz") {
                        append(" (")
                        append(cellularBandInfo.frequencyLabel)
                        append(")")
                    }
                }

                // Line 1: Full Carrier + Band + Frequency on left, SINR on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = carrierPrefix,
                        color = ProColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    val sinrText = cellularBandInfo.sinrDb?.let { "SINR $it dB" } ?: "SINR --"
                    Text(
                        text = sinrText,
                        color = if (cellularBandInfo.isCongested) ProColors.SoftAmber else ProColors.NeonGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Line 2: Full Performance Tier Badge on left, RSRP on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(tierColor.copy(alpha = 0.16f))
                            .border(1.dp, tierColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = cellularBandInfo.tier.label,
                            color = tierColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val rsrpText = cellularBandInfo.rsrpDbm?.let { "RSRP $it dBm" } ?: "RSRP --"
                    Text(
                        text = rsrpText,
                        color = ProColors.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }

                if (cellularBandInfo.isCongested) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = "Low SINR (< 5 dB): tower congestion or interference may cause ping spikes even with strong bars.",
                        color = ProColors.SoftAmber,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            } else {
                Text(
                    text = if (cellularBandInfo.carrierName.isNotEmpty()) {
                        "${cellularBandInfo.carrierName} • Waiting for registered 4G/5G band info"
                    } else {
                        "Cellular Band Analyzer • No active registered cell"
                    },
                    color = ProColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun SmartBandDropAlertBanner(
    alert: BandDropAlert,
    onRefreshData: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ProColors.SoftAmber.copy(alpha = 0.12f))
            .border(1.dp, ProColors.SoftAmber.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "Switched to ${alert.bandCode} (${alert.frequencyLabel}) Coverage Band. Indoor reach is strong, but peak gaming speed may be lower.",
                    color = ProColors.TextPrimary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    CloseCrossIcon(color = ProColors.TextSecondary, modifier = Modifier.size(11.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(ProColors.SoftAmber.copy(alpha = 0.22f))
                        .border(1.dp, ProColors.SoftAmber.copy(alpha = 0.70f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onRefreshData)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Refresh Data",
                        color = ProColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun PriorityApplicationsCard(
    priorityApps: List<PriorityAppItem>,
    onAddClick: () -> Unit,
    onToggleApp: (String, Boolean) -> Unit,
    onRemoveApp: (String) -> Unit,
    loadAppIcon: suspend (String) -> ImageBitmap?
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Priority Applications",
                        color = ProColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Select apps to prioritize network access.",
                        color = ProColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(ProColors.ElectricPurple, ProColors.ElectricPurple.copy(alpha = 0.85f))
                            )
                        )
                        .clickable(onClick = onAddClick)
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+ Add",
                        color = ProColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (priorityApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ProColors.DeepNavy.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .clickable(onClick = onAddClick)
                        .padding(vertical = 18.dp, horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No apps selected yet. Tap + Add to whitelist games for zero-detour routing.",
                        color = ProColors.TextSecondary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 176.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(priorityApps, key = { it.packageName }) { app ->
                        PriorityAppRow(
                            app = app,
                            onToggle = { enabled -> onToggleApp(app.packageName, enabled) },
                            onRemove = { onRemoveApp(app.packageName) },
                            loadAppIcon = loadAppIcon
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriorityAppRow(
    app: PriorityAppItem,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
    loadAppIcon: suspend (String) -> ImageBitmap?
) {
    val bgColor = if (app.isEnabled) {
        ProColors.ElectricPurple.copy(alpha = 0.16f)
    } else {
        ProColors.DeepNavy.copy(alpha = 0.55f)
    }
    val borderColor = if (app.isEnabled) {
        ProColors.ElectricPurple.copy(alpha = 0.48f)
    } else {
        Color.White.copy(alpha = 0.08f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable { onToggle(!app.isEnabled) }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconImage(
            packageName = app.packageName,
            loadIcon = loadAppIcon,
            modifier = Modifier.size(34.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                color = ProColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (app.isGame) ProColors.NeonBlue.copy(alpha = 0.16f)
                            else Color.White.copy(alpha = 0.08f)
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = app.categoryLabel,
                        color = if (app.isGame) ProColors.NeonBlue else ProColors.TextSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (app.isEnabled) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Direct Route",
                        color = ProColors.SoftViolet,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Checkbox(
            checked = app.isEnabled,
            onCheckedChange = onToggle,
            colors = CheckboxDefaults.colors(
                checkedColor = ProColors.ElectricPurple,
                uncheckedColor = ProColors.TextSecondary,
                checkmarkColor = ProColors.TextPrimary
            ),
            modifier = Modifier.size(30.dp)
        )

        Spacer(modifier = Modifier.width(4.dp))

        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            CloseCrossIcon(
                color = ProColors.TextSecondary,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun OptimizationInfoRow(
    isActive: Boolean,
    telemetry: NetworkTelemetry
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Column 1: Network Stability
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StabilityNodeIcon(
                    color = if (isActive) ProColors.NeonGreen else ProColors.SoftViolet,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Network Stability",
                    color = ProColors.TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Text(
                    text = if (isActive) "Background Blocked" else "Standby",
                    color = if (isActive) ProColors.NeonGreen else ProColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            VerticalHairlineDivider()

            // Column 2: Available Bandwidth
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SpeedometerIcon(
                    color = ProColors.NeonBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Bandwidth",
                    color = ProColors.TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                val bwText = when {
                    !telemetry.isConnected -> "0.0 Mbps"
                    telemetry.isTrafficMonitoringActive && telemetry.measuredDownstreamMbps >= 0.05 ->
                        formatRateMbps(telemetry.measuredDownstreamMbps, decimals = 1)
                    telemetry.linkDownstreamMbps > 0.0 ->
                        "${formatRateMbps(telemetry.linkDownstreamMbps, decimals = 0)} Link"
                    else -> "0.0 Mbps"
                }
                Text(
                    text = bwText,
                    color = ProColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            VerticalHairlineDivider()

            // Column 3: Gaming Mode
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LightningBoltIcon(
                    color = if (isActive) ProColors.NeonGreen else ProColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "Gaming Mode",
                    color = ProColors.TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Text(
                    text = if (isActive) "Active" else "Inactive",
                    color = if (isActive) ProColors.NeonGreen else ProColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VerticalHairlineDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(38.dp)
            .background(Color.White.copy(alpha = 0.10f))
    )
}

@Composable
private fun VpnDisclosureDialog(
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ProColors.DarkBlue,
        titleContentColor = ProColors.TextPrimary,
        textContentColor = ProColors.TextSecondary,
        title = {
            Text(
                text = "Local Firewall Disclosure",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Text(
                text = "Pro Network uses Android's local VpnService on-device to block background apps from consuming bandwidth while letting your selected priority games bypass directly to the hardware network.\n\n" +
                    "• 100% on-device: zero traffic is sent to any external server.\n" +
                    "• Honest limits: local filtering reduces background contention, but cannot override carrier cell tower congestion or external server ping.",
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        },
        confirmButton = {
            TextButton(onClick = onAccept) {
                Text(
                    text = "I Understand, Enable",
                    color = ProColors.NeonGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    color = ProColors.TextSecondary
                )
            }
        }
    )
}

@Composable
private fun GamingDnsCard(
    dnsSelection: DnsSelection,
    dnsDisplayName: String,
    dotHostname: String?,
    onOpenDnsSelector: () -> Unit,
    onApplyPrivateDns: (String) -> Unit
) {
    val isDefault = dnsSelection.presetId == DnsSelection.DEFAULT_DNS_ID
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        onClick = onOpenDnsSelector
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gaming DNS",
                        color = ProColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = dnsDisplayName,
                        color = if (isDefault) ProColors.TextSecondary else ProColors.NeonBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (dotHostname != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(ProColors.NeonGreen.copy(alpha = 0.16f))
                                .border(1.dp, ProColors.NeonGreen.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .clickable { onApplyPrivateDns(dotHostname) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Private DNS",
                                color = ProColors.NeonGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(ProColors.ElectricPurple.copy(alpha = 0.24f))
                            .border(1.dp, ProColors.ElectricPurple.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Select / Test",
                            color = ProColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreMatchNetworkCheckCard(
    dnsPresets: List<DnsPreset>,
    preMatchTestDns: DnsPreset?,
    selectedRegion: GamingRegion,
    isTesting: Boolean,
    progress: Float,
    result: MatchReadinessResult?,
    onSelectPreMatchDns: (DnsPreset?) -> Unit,
    onSelectRegion: (GamingRegion) -> Unit,
    onRunTest: () -> Unit
) {
    var showTestDnsPicker by remember { mutableStateOf(false) }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pre-Match Network Check",
                        color = ProColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "15-probe regional ping, jitter & loss test",
                        color = ProColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(ProColors.ElectricPurple, ProColors.NeonBlue)
                            )
                        )
                        .clickable(enabled = !isTesting, onClick = onRunTest)
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = if (isTesting) "Testing..." else "Run 5s Test",
                        color = ProColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Region selector pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GamingRegion.entries.forEach { region ->
                    val selected = region == selectedRegion
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) ProColors.NeonBlue.copy(alpha = 0.20f)
                                else ProColors.DeepNavy.copy(alpha = 0.60f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) ProColors.NeonBlue else Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable(enabled = !isTesting) { onSelectRegion(region) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = region.label,
                            color = if (selected) ProColors.TextPrimary else ProColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Independent Test DNS selector row for Pre-Match Check
            val activeTestDnsLabel = if (preMatchTestDns == null) {
                "Phone DNS (Default)"
            } else {
                "${preMatchTestDns.name} (${preMatchTestDns.primaryIp})"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ProColors.DeepNavy.copy(alpha = 0.58f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                    .clickable(enabled = !isTesting) { showTestDnsPicker = true }
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Test DNS: $activeTestDnsLabel",
                    color = if (preMatchTestDns == null) ProColors.TextSecondary else ProColors.SoftViolet,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Change",
                    color = ProColors.NeonBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (isTesting) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = ProColors.NeonBlue,
                    trackColor = ProColors.DeepNavy
                )
            }

            if (result != null) {
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadinessMetricTile(
                        title = "Avg Ping",
                        value = if (result.successfulProbes > 0) "${result.avgPingMs} ms" else "--",
                        accent = when {
                            result.successfulProbes == 0 -> ProColors.ErrorRed
                            result.avgPingMs < 65 -> ProColors.NeonGreen
                            result.avgPingMs < 110 -> ProColors.NeonBlue
                            else -> ProColors.SoftAmber
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ReadinessMetricTile(
                        title = "Jitter",
                        value = if (result.successfulProbes >= 2) "${result.jitterMs} ms" else "--",
                        accent = when {
                            result.jitterMs < 15 -> ProColors.NeonGreen
                            result.jitterMs <= 35 -> ProColors.NeonBlue
                            else -> ProColors.SoftAmber
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ReadinessMetricTile(
                        title = "Packet Loss",
                        value = "${result.packetLossPercent}%",
                        accent = if (result.packetLossPercent == 0) ProColors.NeonGreen else ProColors.ErrorRed,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                val badgeColor = when (result.level) {
                    MatchReadinessLevel.TOURNAMENT_READY -> ProColors.NeonGreen
                    MatchReadinessLevel.PLAYABLE -> ProColors.NeonBlue
                    MatchReadinessLevel.UNSTABLE -> ProColors.SoftAmber
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(badgeColor.copy(alpha = 0.16f))
                            .border(1.dp, badgeColor.copy(alpha = 0.60f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = result.level.label,
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${result.region.label} • ${result.successfulProbes}/${result.totalProbes} probes",
                        color = ProColors.TextSecondary,
                        fontSize = 10.sp
                    )
                }

                if (result.resolvedIp.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    val dnsTiming = result.dnsLookupMs?.let { " (${it} ms DNS)" } ?: ""
                    Text(
                        text = "Resolved via ${result.testDnsName}: ${result.resolvedIp}$dnsTiming",
                        color = ProColors.TextSecondary.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showTestDnsPicker) {
        PreMatchDnsPickerDialog(
            presets = dnsPresets,
            selectedPreset = preMatchTestDns,
            onSelect = { preset ->
                onSelectPreMatchDns(preset)
                showTestDnsPicker = false
            },
            onDismiss = { showTestDnsPicker = false }
        )
    }
}

@Composable
private fun PreMatchDnsPickerDialog(
    presets: List<DnsPreset>,
    selectedPreset: DnsPreset?,
    onSelect: (DnsPreset?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ProColors.DarkBlue,
        titleContentColor = ProColors.TextPrimary,
        textContentColor = ProColors.TextSecondary,
        title = {
            Text(
                text = "Select Test DNS Server",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Only used for the 5s Pre-Match test—does not change your phone or VPN DNS.",
                    color = ProColors.TextSecondary,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "phone_default") {
                        val isSelected = selectedPreset == null
                        PreMatchDnsOptionRow(
                            title = "Phone DNS (Default)",
                            subtitle = "Uses current carrier / Wi-Fi / Private DNS",
                            isSelected = isSelected,
                            onClick = { onSelect(null) }
                        )
                    }
                    items(presets.filter { it.primaryIp.isNotBlank() }, key = { it.id }) { preset ->
                        val isSelected = selectedPreset?.id == preset.id
                        PreMatchDnsOptionRow(
                            title = preset.name,
                            subtitle = preset.primaryIp,
                            isSelected = isSelected,
                            onClick = { onSelect(preset) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Close", color = ProColors.NeonBlue)
            }
        }
    )
}

@Composable
private fun PreMatchDnsOptionRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isSelected) ProColors.ElectricPurple.copy(alpha = 0.22f)
                else ProColors.DeepNavy.copy(alpha = 0.60f)
            )
            .border(
                width = 1.dp,
                color = if (isSelected) ProColors.ElectricPurple else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = ProColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = ProColors.TextSecondary,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
        if (isSelected) {
            Text(
                text = "Active",
                color = ProColors.NeonGreen,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ReadinessMetricTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ProColors.DeepNavy.copy(alpha = 0.68f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = ProColors.TextSecondary,
            fontSize = 10.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            color = accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatRateMbps(mbps: Double, decimals: Int): String {
    return if (mbps >= 1000.0) {
        val gbps = mbps / 1000.0
        String.format(Locale.US, "%.2f Gbps", gbps).replace(".00 Gbps", ".0 Gbps")
    } else {
        String.format(Locale.US, "%.${decimals}f Mbps", mbps)
    }
}
