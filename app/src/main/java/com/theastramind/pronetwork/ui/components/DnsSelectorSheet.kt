package com.theastramind.pronetwork.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theastramind.pronetwork.data.DnsRepository
import com.theastramind.pronetwork.domain.model.DnsBenchmarkResult
import com.theastramind.pronetwork.domain.model.DnsPreset
import com.theastramind.pronetwork.domain.model.DnsSelection
import com.theastramind.pronetwork.ui.theme.ProColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DnsSelectorSheet(
    presets: List<DnsPreset>,
    currentSelection: DnsSelection,
    benchmarks: Map<String, DnsBenchmarkResult>,
    isBenchmarking: Boolean,
    onRunBenchmark: () -> Unit,
    onSelectDns: (DnsSelection) -> Unit,
    onApplyPrivateDns: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customPrimary by remember(currentSelection.customPrimary) {
        mutableStateOf(currentSelection.customPrimary)
    }
    var customSecondary by remember(currentSelection.customSecondary) {
        mutableStateOf(currentSelection.customSecondary)
    }
    var customError by remember { mutableStateOf<String?>(null) }

    val fastestPresetId = remember(benchmarks) {
        benchmarks.values
            .filter { !it.isTimeout && it.latencyMs != null }
            .minByOrNull { it.latencyMs!! }
            ?.presetId
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ProColors.DeepNavy,
        contentColor = ProColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gaming DNS Selector",
                        color = ProColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Carrier Native is default • Test live UDP latency before applying",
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
                        .clickable(enabled = !isBenchmarking, onClick = onRunBenchmark)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBenchmarking) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                color = ProColors.TextPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Testing...",
                                color = ProColors.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Text(
                            text = "Test Fastest DNS",
                            color = ProColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val selectedDot = remember(presets, currentSelection) {
                presets.firstOrNull { it.id == currentSelection.presetId }?.dotHostname
                    ?.takeIf { it.isNotBlank() }
            }
            if (selectedDot != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ProColors.NeonGreen.copy(alpha = 0.12f))
                        .border(1.dp, ProColors.NeonGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable { onApplyPrivateDns(selectedDot) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Apply System-Wide via Private DNS",
                                color = ProColors.NeonGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Copies $selectedDot & opens Private DNS settings",
                                color = ProColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Copy & Open →",
                            color = ProColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(presets, key = { it.id }) { preset ->
                    val isSelected = currentSelection.presetId == preset.id
                    val bench = benchmarks[preset.id]
                    val isFastest = fastestPresetId != null && fastestPresetId == preset.id

                    DnsPresetRow(
                        preset = preset,
                        isSelected = isSelected,
                        benchmark = bench,
                        isFastest = isFastest,
                        onClick = {
                            onSelectDns(
                                currentSelection.copy(presetId = preset.id)
                            )
                            onDismiss()
                        }
                    )
                }

                item(key = DnsSelection.CUSTOM_DNS_ID) {
                    val isCustomSelected = currentSelection.presetId == DnsSelection.CUSTOM_DNS_ID
                    val customBench = benchmarks[DnsSelection.CUSTOM_DNS_ID]

                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        isHighlighted = isCustomSelected
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Custom IPv4 Entry",
                                    color = ProColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (customBench != null) {
                                    BenchmarkBadge(
                                        result = customBench,
                                        isFastest = fastestPresetId == DnsSelection.CUSTOM_DNS_ID
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Ipv4InputField(
                                    value = customPrimary,
                                    placeholder = "Primary (e.g. 1.1.1.1)",
                                    onValueChange = {
                                        customPrimary = it
                                        customError = null
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                Ipv4InputField(
                                    value = customSecondary,
                                    placeholder = "Secondary (optional)",
                                    onValueChange = {
                                        customSecondary = it
                                        customError = null
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (customError != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = customError!!,
                                    color = ProColors.ErrorRed,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ProColors.ElectricPurple.copy(alpha = 0.25f))
                                    .border(1.dp, ProColors.ElectricPurple.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                                    .clickable {
                                        val p = customPrimary.trim()
                                        val s = customSecondary.trim()
                                        if (!DnsRepository.isValidIpv4(p)) {
                                            customError = "Enter a valid Primary IPv4 address"
                                            return@clickable
                                        }
                                        if (s.isNotEmpty() && !DnsRepository.isValidIpv4(s)) {
                                            customError = "Secondary IPv4 is invalid"
                                            return@clickable
                                        }
                                        onSelectDns(
                                            DnsSelection(
                                                presetId = DnsSelection.CUSTOM_DNS_ID,
                                                customPrimary = p,
                                                customSecondary = s
                                            )
                                        )
                                        onDismiss()
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Apply Custom DNS",
                                    color = ProColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DnsPresetRow(
    preset: DnsPreset,
    isSelected: Boolean,
    benchmark: DnsBenchmarkResult?,
    isFastest: Boolean,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 15.dp,
        isHighlighted = isSelected,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = preset.name,
                        color = ProColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(ProColors.ElectricPurple.copy(alpha = 0.28f))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "Selected",
                                color = ProColors.SoftViolet,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = if (preset.primaryIp.isEmpty()) {
                    preset.note
                } else if (preset.dotHostname.isNotBlank()) {
                    "${preset.primaryIp} • ${preset.secondaryIp}  (${preset.dotHostname})"
                } else {
                    "${preset.primaryIp} • ${preset.secondaryIp}"
                }
                Text(
                    text = subtitle,
                    color = ProColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (benchmark != null) {
                Spacer(modifier = Modifier.width(8.dp))
                BenchmarkBadge(result = benchmark, isFastest = isFastest)
            }
        }
    }
}

@Composable
private fun BenchmarkBadge(
    result: DnsBenchmarkResult,
    isFastest: Boolean
) {
    val color = when {
        result.isTimeout || result.latencyMs == null -> ProColors.TextSecondary
        isFastest || result.latencyMs < 35 -> ProColors.NeonGreen
        result.latencyMs < 80 -> ProColors.NeonBlue
        else -> ProColors.SoftAmber
    }
    val label = when {
        result.isTimeout || result.latencyMs == null -> "Timeout"
        isFastest -> "${result.latencyMs} ms ★"
        else -> "${result.latencyMs} ms"
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun Ipv4InputField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ProColors.DeepNavy.copy(alpha = 0.85f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = ProColors.TextSecondary.copy(alpha = 0.65f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = ProColors.TextPrimary, fontSize = 12.sp),
            cursorBrush = SolidColor(ProColors.NeonBlue),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
