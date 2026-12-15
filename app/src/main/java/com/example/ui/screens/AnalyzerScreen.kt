package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.WifiNetworkInfo
import com.example.ui.NetworkUiState
import com.example.ui.components.KpiTile
import com.example.ui.components.MonoPill
import com.example.ui.components.SignalBars
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlinx.coroutines.delay

@Composable
fun AnalyzerScreen(
    state: NetworkUiState,
    onSampleSignal: () -> Unit,
    onRefreshNetworks: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedBand by rememberSaveable { mutableStateOf("2.4 GHz") }

    // Poll active Wi-Fi signal every 1.2s while Analyzer tab is visible
    LaunchedEffect(Unit) {
        while (true) {
            onSampleSignal()
            delay(1200)
        }
    }

    val history = state.signalHistoryDbm
    val latestRssi = history.lastOrNull() ?: state.activeConnection?.rssiDbm
    val avgRssi = if (history.isNotEmpty()) history.average().toInt() else latestRssi
    val maxRssi = history.maxOrNull() ?: latestRssi
    val minRssi = history.minOrNull() ?: latestRssi

    val bandNetworks = if (selectedBand == "2.4 GHz") {
        state.networks.filter { it.bandLabel == "2.4 GHz" }
    } else {
        state.networks.filter { it.bandLabel == "5 GHz" || it.bandLabel == "6 GHz" }
    }

    val channelList = if (selectedBand == "2.4 GHz") {
        listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)
    } else {
        listOf(36, 40, 44, 48, 52, 56, 60, 64, 100, 149, 153, 157, 161)
    }

    val channelCounts = channelList.associateWith { ch ->
        bandNetworks.count { it.channel == ch }
    }

    val recommendedChannels = if (selectedBand == "2.4 GHz") {
        // Non-overlapping channels scored by nearby occupancy (including adjacent overlap)
        listOf(1, 6, 11).sortedBy { target ->
            bandNetworks.sumOf { net ->
                val dist = kotlin.math.abs(net.channel - target)
                when {
                    dist == 0 -> 3
                    dist <= 2 -> 2
                    dist <= 4 -> 1
                    else -> 0
                }
            }
        }.take(2)
    } else {
        channelList.sortedBy { channelCounts[it] ?: 0 }.take(2)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(ElectricBlue.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Wi-Fi Analyzer",
                            style = MaterialTheme.typography.displaySmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Live Signal & Channel Congestion",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = onRefreshNetworks,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SlateSurfaceElevated)
                            .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
                            .testTag("analyzer_refresh_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh scan", tint = CyanPrimary)
                    }
                }
            }

            // KPI Summary
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Current",
                        value = latestRssi?.let { "$it dBm" } ?: "—",
                        accent = CyanPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Average",
                        value = avgRssi?.let { "$it dBm" } ?: "—",
                        accent = ElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Link",
                        value = state.activeConnection?.linkSpeedMbps?.let { "${it}M" } ?: "—",
                        accent = EmeraldOnline,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Live Signal Line Graph Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SlateSurface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Signal Strength (Live)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        if (state.activeConnection?.ssid != null) {
                            MonoPill(text = state.activeConnection.ssid.take(16), textColor = CyanPrimary)
                        }
                    }

                    SignalLineChart(
                        samples = history,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Peak: ${maxRssi ?: "—"} dBm", style = MaterialTheme.typography.labelSmall, color = EmeraldOnline)
                        Text("Low: ${minRssi ?: "—"} dBm", style = MaterialTheme.typography.labelSmall, color = AmberWarn)
                        Text("Samples: ${history.size}/30", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    }
                }
            }

            // Channel Congestion Chart
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SlateSurface)
                        .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Channel Congestion", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("2.4 GHz", "5 GHz").forEach { band ->
                                val selected = band == selectedBand
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedBand = band },
                                    label = { Text(band, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = CyanPrimary,
                                        containerColor = SlateSurfaceElevated,
                                        labelColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("analyzer_band_${band.replace(" ", "_")}")
                                )
                            }
                        }
                    }

                    ChannelCongestionChart(
                        channelCounts = channelCounts,
                        activeChannel = state.activeConnection?.channel ?: 0,
                        recommended = recommendedChannels,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    )

                    // Recommended channels pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(EmeraldContainer.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Best $selectedBand Channels", style = MaterialTheme.typography.labelLarge, color = EmeraldOnline)
                        Text(
                            text = recommendedChannels.joinToString(", ") { "CH $it" },
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Networks on selected band
            item {
                Text(
                    text = "$selectedBand Access Points (${bandNetworks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }

            if (bandNetworks.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SlateSurface)
                            .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                            .padding(16.dp)
                    ) {
                        Text("No $selectedBand networks detected in the current scan.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            } else {
                items(bandNetworks.sortedByDescending { it.rssiDbm }, key = { it.id }) { net ->
                    BandApRow(net)
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SignalLineChart(
    samples: List<Int>,
    modifier: Modifier = Modifier
) {
    val data = if (samples.size >= 2) samples else listOf(-60, -60)

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg.copy(alpha = 0.65f))
            .padding(12.dp)
    ) {
        val w = size.width
        val h = size.height
        val minDbm = -100f
        val maxDbm = -30f

        // Grid lines at -40, -60, -80
        listOf(-40f, -60f, -80f).forEach { level ->
            val y = h * (1f - (level - minDbm) / (maxDbm - minDbm))
            drawLine(
                color = SlateBorder.copy(alpha = 0.6f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val stepX = if (data.size > 1) w / (data.size - 1) else w
        val linePath = Path()
        val fillPath = Path()

        data.forEachIndexed { idx, rssi ->
            val clamped = rssi.toFloat().coerceIn(minDbm, maxDbm)
            val x = idx * stepX
            val y = h * (1f - (clamped - minDbm) / (maxDbm - minDbm))
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (idx == data.lastIndex) {
                fillPath.lineTo(x, h)
                fillPath.close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(CyanPrimary.copy(alpha = 0.35f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = CyanPrimary,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val lastX = (data.size - 1) * stepX
        val lastY = h * (1f - (data.last().toFloat().coerceIn(minDbm, maxDbm) - minDbm) / (maxDbm - minDbm))
        drawCircle(color = CyanPrimary.copy(alpha = 0.3f), radius = 8.dp.toPx(), center = Offset(lastX, lastY))
        drawCircle(color = CyanPrimary, radius = 4.dp.toPx(), center = Offset(lastX, lastY))
    }
}

@Composable
private fun ChannelCongestionChart(
    channelCounts: Map<Int, Int>,
    activeChannel: Int,
    recommended: List<Int>,
    modifier: Modifier = Modifier
) {
    val entries = channelCounts.entries.toList()
    val maxCount = (entries.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)

    Column(modifier = modifier, verticalArrangement = Arrangement.SpaceBetween) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianBg.copy(alpha = 0.65f))
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            if (entries.isEmpty()) return@Canvas
            val barSpacing = 6.dp.toPx()
            val barWidth = ((size.width - barSpacing * (entries.size - 1)) / entries.size).coerceAtLeast(6.dp.toPx())

            entries.forEachIndexed { idx, (ch, count) ->
                val x = idx * (barWidth + barSpacing)
                val heightFrac = if (count == 0) 0.08f else (count.toFloat() / maxCount).coerceIn(0.18f, 1f)
                val barH = size.height * heightFrac
                val barColor = when {
                    ch == activeChannel -> CyanPrimary
                    count >= 3 -> CoralAlert
                    count == 2 -> AmberWarn
                    ch in recommended -> EmeraldOnline
                    else -> ElectricBlue.copy(alpha = 0.7f)
                }
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, size.height - barH),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            entries.forEach { (ch, _) ->
                Text(
                    text = "$ch",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (ch == activeChannel) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (ch == activeChannel) CyanPrimary else if (ch in recommended) EmeraldOnline else TextTertiary
                )
            }
        }
    }
}

@Composable
private fun BandApRow(network: WifiNetworkInfo) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SlateSurfaceElevated)
            .border(
                1.dp,
                if (network.isConnected) CyanPrimary.copy(alpha = 0.5f) else SlateBorder,
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Wifi,
            contentDescription = null,
            tint = if (network.isConnected) CyanPrimary else ElectricBlue,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(network.ssid, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text("CH ${network.channel} · ${network.frequencyMhz} MHz · ${network.security}", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
        MonoPill(text = "${network.rssiDbm} dBm")
        Spacer(modifier = Modifier.width(8.dp))
        SignalBars(qualityPercent = network.signalQualityPercent)
    }
}
