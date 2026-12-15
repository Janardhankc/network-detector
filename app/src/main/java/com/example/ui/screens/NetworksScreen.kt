package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.NetworkFilter
import com.example.data.WifiNetworkInfo
import com.example.ui.NetworkUiState
import com.example.ui.components.KpiTile
import com.example.ui.components.MonoPill
import com.example.ui.components.RadarHeroGraphic
import com.example.ui.components.SecurityBadge
import com.example.ui.components.SignalBars
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BlueContainer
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

@Composable
fun NetworksScreen(
    state: NetworkUiState,
    onRequestPermissions: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onScanNow: () -> Unit,
    onSelectFilter: (NetworkFilter) -> Unit,
    onNetworkClick: (WifiNetworkInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = state.activeConnection
    val isBusy = state.isScanningWifi || state.isScanningSubnet

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Subtle ambient radial atmosphere glow behind header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            CyanPrimary.copy(alpha = 0.14f),
                            ElectricBlue.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    )
                )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Header Banner
            item {
                HeroBanner(
                    state = state,
                    isBusy = isBusy,
                    onScanNow = onScanNow
                )
            }

            // KPI Metrics Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Networks",
                        value = state.networks.size.toString(),
                        accent = CyanPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Devices",
                        value = state.devices.size.toString(),
                        accent = ElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Open Ports",
                        value = state.totalVisiblePorts.toString(),
                        accent = if (state.totalVisiblePorts > 0) AmberWarn else EmeraldOnline,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Permission Request Banner
            item {
                AnimatedVisibility(visible = !state.hasPermissions) {
                    PermissionBannerCard(onRequestPermissions = onRequestPermissions)
                }
            }

            // Active Subnet Scan Progress Strip
            item {
                AnimatedVisibility(visible = state.isScanningSubnet) {
                    val progress = if (state.subnetTotalCount > 0) {
                        state.subnetScannedCount.toFloat() / state.subnetTotalCount.toFloat()
                    } else 0f
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(BlueContainer.copy(alpha = 0.65f))
                            .border(1.dp, ElectricBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Probing LAN subnet ${active?.subnetCidr.orEmpty()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "${state.subnetScannedCount}/${state.subnetTotalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricBlue
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = ElectricBlue,
                            trackColor = SlateBorder
                        )
                    }
                }
            }

            // Section Header + Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.available_networks),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${state.filteredNetworks.size} found",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NetworkFilter.entries) { filter ->
                            val selected = filter == state.selectedFilter
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectFilter(filter) },
                                label = {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = CyanPrimary,
                                    containerColor = SlateSurface,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = SlateBorder,
                                    selectedBorderColor = CyanPrimary.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Network List or Empty State
            if (state.filteredNetworks.isEmpty()) {
                item {
                    EmptyNetworksCard(
                        isWifiEnabled = state.isWifiEnabled,
                        onOpenWifiSettings = onOpenWifiSettings,
                        onScanNow = onScanNow
                    )
                }
            } else {
                items(
                    items = state.filteredNetworks,
                    key = { it.id }
                ) { network ->
                    WifiNetworkCard(
                        network = network,
                        deviceCount = if (network.isConnected) state.devices.size else null,
                        portCount = if (network.isConnected) state.totalVisiblePorts else null,
                        subnetCidr = if (network.isConnected) active?.subnetCidr else null,
                        onClick = { onNetworkClick(network) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun HeroBanner(
    state: NetworkUiState,
    isBusy: Boolean,
    onScanNow: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (state.activeConnection?.hasActiveLan == true) EmeraldOnline else AmberWarn)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.activeConnection?.hasActiveLan == true) {
                        "ACTIVE · ${state.activeConnection.localIp}"
                    } else {
                        "NO ACTIVE LAN"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.activeConnection?.hasActiveLan == true) EmeraldOnline else AmberWarn
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary
            )
            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onScanNow,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanPrimary,
                    contentColor = ObsidianBg,
                    disabledContainerColor = CyanContainer,
                    disabledContentColor = CyanPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.testTag("scan_now_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CyanPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.scanning), style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.scan_now), style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        RadarHeroGraphic(
            isScanning = isBusy,
            nodeCount = state.devices.size.coerceAtLeast(state.networks.size),
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun PermissionBannerCard(onRequestPermissions: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(AmberContainer.copy(alpha = 0.72f))
            .border(1.dp, AmberWarn.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = AmberWarn,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }
        Text(
            text = stringResource(R.string.permission_body),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Button(
            onClick = onRequestPermissions,
            colors = ButtonDefaults.buttonColors(containerColor = AmberWarn, contentColor = ObsidianBg),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("grant_permission_button")
        ) {
            Text(stringResource(R.string.grant_permission), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun WifiNetworkCard(
    network: WifiNetworkInfo,
    deviceCount: Int?,
    portCount: Int?,
    subnetCidr: String?,
    onClick: () -> Unit
) {
    val borderColor = if (network.isConnected) CyanPrimary.copy(alpha = 0.65f) else SlateBorder
    val bgBrush = if (network.isConnected) {
        Brush.linearGradient(
            listOf(
                CyanContainer.copy(alpha = 0.45f),
                SlateSurfaceElevated
            )
        )
    } else {
        Brush.linearGradient(listOf(SlateSurface, SlateSurfaceElevated))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag("network_card_${network.ssid}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (network.isConnected) CyanContainer else SlateSurfaceElevated)
                    .border(
                        1.dp,
                        if (network.isConnected) CyanPrimary.copy(alpha = 0.4f) else SlateBorder,
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (network.isConnected) Icons.Rounded.Router else Icons.Rounded.Wifi,
                    contentDescription = network.ssid,
                    tint = if (network.isConnected) CyanPrimary else ElectricBlue,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = network.ssid,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (network.isConnected) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(EmeraldContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.connected_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOnline
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "BSSID ${network.bssid} · ${network.rssiDbm} dBm",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
            SignalBars(qualityPercent = network.signalQualityPercent)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = "Inspect network",
                tint = TextTertiary,
                modifier = Modifier.size(14.dp)
            )
        }

        // Metadata badges
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SecurityBadge(security = network.security, isOpen = network.isOpen)
            MonoPill(text = network.bandLabel, textColor = ElectricBlue)
            if (network.channel > 0) {
                MonoPill(text = "CH ${network.channel}")
            }
            if (network.linkSpeedMbps != null) {
                MonoPill(text = "${network.linkSpeedMbps} Mbps", textColor = CyanPrimary)
            }
        }

        // Connected network summary bar
        if (network.isConnected && deviceCount != null && portCount != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBg.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subnetCidr ?: "Local Subnet",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanPrimary
                )
                Text(
                    text = "$deviceCount devices · $portCount open ports",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun EmptyNetworksCard(
    isWifiEnabled: Boolean,
    onOpenWifiSettings: () -> Unit,
    onScanNow: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.WifiOff,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = if (isWifiEnabled) "No Wi-Fi Networks Visible" else "Wi-Fi Is Turned Off",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        Text(
            text = if (isWifiEnabled) {
                "Android may throttle background scans or require Location services to be enabled. Tap Scan Now or check Wi-Fi settings."
            } else {
                "Enable Wi-Fi to discover nearby wireless networks and inspect connected LAN devices."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onOpenWifiSettings,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("open_wifi_settings_button")
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.open_wifi_settings))
            }
            Button(
                onClick = onScanNow,
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("empty_scan_now_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.scan_now))
            }
        }
    }
}
