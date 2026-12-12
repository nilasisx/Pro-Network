package com.theastramind.pronetwork.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.theastramind.pronetwork.BuildConfig
import com.theastramind.pronetwork.domain.model.UsageDataInsight
import com.theastramind.pronetwork.domain.model.UserPreferences
import com.theastramind.pronetwork.ui.components.BackArrowIcon
import com.theastramind.pronetwork.ui.components.GlassCard
import com.theastramind.pronetwork.ui.theme.ProColors
import java.util.Locale

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    dnsDisplayName: String,
    usageInsight: UsageDataInsight?,
    hasUsageStatsPermission: () -> Boolean,
    onRefreshUsageInsight: () -> Unit,
    onAutoStartToggle: (Boolean) -> Unit,
    onTrafficMonitoringToggle: (Boolean) -> Unit,
    onFloatingAlertsToggle: (Boolean) -> Unit,
    onOpenDnsSelector: () -> Unit,
    onManageAppsClick: () -> Unit,
    onClearPriorityApps: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scrollState = rememberScrollState()

    var isIgnoringBattery by remember { mutableStateOf(checkIgnoringBattery(context)) }
    var usagePermGranted by remember { mutableStateOf(hasUsageStatsPermission()) }
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var pendingOverlayEnable by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (usagePermGranted) {
            onRefreshUsageInsight()
        }
    }

    // Re-check permissions when user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isIgnoringBattery = checkIgnoringBattery(context)
                val grantedNow = hasUsageStatsPermission()
                usagePermGranted = grantedNow
                if (grantedNow) {
                    onRefreshUsageInsight()
                }
                val overlayNow = Settings.canDrawOverlays(context)
                canDrawOverlays = overlayNow
                if (pendingOverlayEnable && overlayNow) {
                    pendingOverlayEnable = false
                    onFloatingAlertsToggle(true)
                } else if (!overlayNow && preferences.floatingAlertsEnabled) {
                    onFloatingAlertsToggle(false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ProColors.DarkBlue.copy(alpha = 0.78f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                BackArrowIcon(color = ProColors.TextPrimary, modifier = Modifier.size(20.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = "Settings",
                    color = ProColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Firewall, telemetry & device power tuning",
                    color = ProColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        // 1. Auto-Start Optimization
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Start Optimization",
                        color = ProColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Automatically activate the local firewall on app launch when priority apps are configured (or toggle anytime via Quick Settings tile).",
                        color = ProColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = preferences.autoStartEnabled,
                    onCheckedChange = onAutoStartToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ProColors.TextPrimary,
                        checkedTrackColor = ProColors.ElectricPurple,
                        uncheckedThumbColor = ProColors.TextSecondary,
                        uncheckedTrackColor = ProColors.DeepNavy
                    )
                )
            }
        }

        // 2. Real-Time Traffic Monitoring + Usage Stats
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Real-Time Traffic Monitoring",
                            color = ProColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Sample TrafficStats every second while the dashboard is open to measure real Mbps throughput.",
                            color = ProColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = preferences.trafficMonitoringEnabled,
                        onCheckedChange = onTrafficMonitoringToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ProColors.TextPrimary,
                            checkedTrackColor = ProColors.NeonBlue,
                            uncheckedThumbColor = ProColors.TextSecondary,
                            uncheckedTrackColor = ProColors.DeepNavy
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Usage Data Insights (24h)",
                            color = ProColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (usagePermGranted) {
                            val insightText = if (usageInsight != null) {
                                "Foreground: ${formatBytes(usageInsight.foregroundBytes)}  •  Background: ${formatBytes(usageInsight.backgroundBytes)}"
                            } else {
                                "Permission granted — loading stats..."
                            }
                            Text(
                                text = insightText,
                                color = ProColors.NeonGreen,
                                fontSize = 11.sp
                            )
                        } else {
                            Text(
                                text = "Optional Usage Access needed for FG/BG breakdown",
                                color = ProColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (!usagePermGranted) {
                        Spacer(modifier = Modifier.width(8.dp))
                        ActionPillButton(
                            label = "Grant",
                            accentColor = ProColors.NeonBlue,
                            onClick = { openUsageAccessSettings(context) }
                        )
                    }
                }
            }
        }

        // 3. Battery Optimization Guidance
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Battery Optimization",
                        color = ProColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (isIgnoringBattery) {
                            "Exempted — Android won't kill the local firewall mid-match."
                        } else {
                            "Recommended: exempt Pro Network so Android doesn't terminate the foreground firewall in-game."
                        },
                        color = if (isIgnoringBattery) ProColors.NeonGreen else ProColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                if (!isIgnoringBattery) {
                    Spacer(modifier = Modifier.width(10.dp))
                    ActionPillButton(
                        label = "Exempt",
                        accentColor = ProColors.ElectricPurple,
                        onClick = { requestBatteryExemption(context) }
                    )
                }
            }
        }

        // 3. In-Game Ghost Alerts (Floating Touch-Pass-Through Pill)
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "In-Game Ghost Alerts",
                            color = ProColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Touch-pass-through floating pill for thermal warnings (≥41°C), band drops, ping spikes & optimizer status. Stays hidden until an alert fires.",
                            color = ProColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = preferences.floatingAlertsEnabled && canDrawOverlays,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable) {
                                if (Settings.canDrawOverlays(context)) {
                                    onFloatingAlertsToggle(true)
                                } else {
                                    pendingOverlayEnable = true
                                    openOverlayPermissionSettings(context)
                                }
                            } else {
                                pendingOverlayEnable = false
                                onFloatingAlertsToggle(false)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ProColors.TextPrimary,
                            checkedTrackColor = ProColors.NeonGreen,
                            uncheckedThumbColor = ProColors.TextSecondary,
                            uncheckedTrackColor = ProColors.DeepNavy
                        )
                    )
                }
                if (!canDrawOverlays) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ProColors.SoftAmber.copy(alpha = 0.10f))
                            .border(1.dp, ProColors.SoftAmber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Android 13+ Restricted Policy Fix: if 'Display over other apps' is grayed out, tap '1. App Info' → tap ⋮ (top-right) → 'Allow restricted settings', then tap '2. Overlay'.",
                                color = ProColors.SoftAmber,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ActionPillButton(
                                    label = "1. App Info (Unlock)",
                                    accentColor = ProColors.SoftViolet,
                                    onClick = { openAppInfoSettings(context) }
                                )
                                ActionPillButton(
                                    label = "2. Overlay",
                                    accentColor = ProColors.SoftAmber,
                                    onClick = {
                                        pendingOverlayEnable = true
                                        openOverlayPermissionSettings(context)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Gaming DNS
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gaming DNS",
                        color = ProColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Active: $dnsDisplayName",
                        color = ProColors.NeonBlue,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                ActionPillButton(
                    label = "Configure",
                    accentColor = ProColors.ElectricPurple,
                    onClick = onOpenDnsSelector
                )
            }
        }

        // 5. Manage Priority Applications
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "Manage Priority Applications",
                    color = ProColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${preferences.priorityPackages.size} saved (${preferences.enabledPriorityPackages.size} active for direct routing).",
                    color = ProColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionPillButton(
                        label = "Edit Apps",
                        accentColor = ProColors.ElectricPurple,
                        onClick = onManageAppsClick
                    )
                    if (preferences.priorityPackages.isNotEmpty()) {
                        ActionPillButton(
                            label = "Clear All",
                            accentColor = ProColors.ErrorRed,
                            onClick = onClearPriorityApps
                        )
                    }
                }
            }
        }

        // 5. About Pro Network
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "About Pro Network",
                    color = ProColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pro Network uses Android's local VpnService firewall entirely on-device. " +
                        "Prioritized apps bypass the local TUN interface via addDisallowedApplication() for zero added ping, " +
                        "while non-whitelisted background apps are dropped locally to reduce bandwidth contention.\n\n" +
                        "What Android allows: local background traffic suppression and real-time TrafficStats telemetry.\n" +
                        "What Android cannot override: external ISP routing, carrier tower congestion, or game server latency.",
                    color = ProColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Pro Network v${BuildConfig.VERSION_NAME} • Developed by The AstraMind",
                    color = ProColors.SoftViolet,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Play Smooth. Stay Ahead.",
                    color = ProColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun ActionPillButton(
    label: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.20f))
            .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = ProColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun checkIgnoringBattery(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

private fun requestBatteryExemption(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: Exception) {
        }
    }
}

private fun openAppInfoSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

private fun openOverlayPermissionSettings(context: Context) {
    try {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
        } catch (_: Exception) {
        }
    }
}

private fun openUsageAccessSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: Exception) {
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
