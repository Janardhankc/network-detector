package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.data.NetworkDevice
import com.example.data.WifiNetworkInfo
import com.example.ui.NetworkUiState
import com.example.ui.components.KpiTile
import com.example.ui.components.MonoPill
import com.example.ui.components.SecurityBadge
import com.example.ui.components.SignalBars
import com.example.ui.components.deviceTypeColor
import com.example.ui.components.deviceTypeIcon
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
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
import com.example.ui.theme.VioletService

@Composable
fun NetworkDetailScreen(
    network: WifiNetworkInfo?,
    state: NetworkUiState,
    onBack: () -> Unit,
    onScanDevices: () -> Unit,
    onStopScan: () -> Unit,
    onSearchChange: (String) -> Unit,
    onDeviceClick: (NetworkDevice) -> Unit,
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val active = state.activeConnection
    val isConnected = network?.isConnected == true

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
                        listOf(
                            (if (isConnected) CyanPrimary else ElectricBlue).copy(alpha = 0.13f),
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
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("network_detail_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = network?.ssid ?: "Network Details",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isConnected) {
                                "Active WLAN · ${active?.subnetCidr ?: "Local Subnet"}"
                            } else {
                                "Nearby WLAN · Radio Specs"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isConnected) CyanPrimary else TextSecondary
                        )
                    }
                    if (network != null) {
                        SignalBars(qualityPercent = network.signalQualityPercent)
                    }
                }
            }

            // Radio & IP Spec Card
            if (network != null) {
                item {
                    NetworkSpecsCard(
                        network = network,
                        active = if (isConnected) active else null
                    )
                }
            }

            if (isConnected) {
                // KPI Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiTile(
                            label = "Devices",
                            value = state.devices.size.toString(),
                            accent = ElectricBlue,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "Ports",
                            value = state.totalVisiblePorts.toString(),
                            accent = AmberWarn,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "Services",
                            value = state.totalAdvertisedServices.toString(),
                            accent = VioletService,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Scan Control + Progress
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.connected_devices),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            if (state.isScanningSubnet) {
                                OutlinedButton(
                                    onClick = onStopScan,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("stop_subnet_scan_button")
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoralAlert)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.stop_scan), color = CoralAlert)
                                }
                            } else {
                                Button(
                                    onClick = onScanDevices,
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("rescan_subnet_button")
                                ) {
                                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Rescan LAN", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        AnimatedVisibility(visible = state.isScanningSubnet) {
                            val progress = if (state.subnetTotalCount > 0) {
                                state.subnetScannedCount.toFloat() / state.subnetTotalCount.toFloat()
                            } else 0f
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BlueContainer.copy(alpha = 0.6f))
                                    .border(1.dp, ElectricBlue.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Discovering hosts & mDNS services…", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    Text("${state.subnetScannedCount}/${state.subnetTotalCount}", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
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

                        // Device search input
                        OutlinedTextField(
                            value = state.deviceSearchQuery,
                            onValueChange = onSearchChange,
                            placeholder = {
                                Text(
                                    "Filter by device name, IP, port, or service",
                                    color = TextTertiary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = TextTertiary)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanPrimary,
                                unfocusedBorderColor = SlateBorder,
                                focusedContainerColor = SlateSurface,
                                unfocusedContainerColor = SlateSurface,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("device_search_input")
                        )
                    }
                }

                // Device list
                if (state.filteredDevices.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SlateSurface)
                                .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Devices, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(36.dp))
                            Text(
                                text = if (state.isScanningSubnet) "Listening for responding hosts…" else "No matching devices found",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Tap Rescan LAN to probe active IPv4 hosts on this subnet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                } else {
                    items(
                        items = state.filteredDevices,
                        key = { it.ip }
                    ) { device ->
                        DeviceCard(
                            device = device,
                            onClick = { onDeviceClick(device) }
                        )
                    }
                }
            } else {
                // Unconnected Wi-Fi Notice
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(AmberContainer.copy(alpha = 0.55f))
                            .border(1.dp, AmberWarn.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = AmberWarn, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Not Currently Connected",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = stringResource(R.string.unconnected_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Button(
                            onClick = onOpenWifiSettings,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberWarn, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("connect_network_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.open_wifi_settings), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun NetworkSpecsCard(
    network: WifiNetworkInfo,
    active: com.example.data.ActiveConnectionInfo?
) {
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SecurityBadge(security = network.security, isOpen = network.isOpen)
            MonoPill(text = network.bandLabel, textColor = ElectricBlue)
            if (network.channel > 0) MonoPill(text = "CH ${network.channel}")
            MonoPill(text = "${network.rssiDbm} dBm")
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SpecRow("BSSID", network.bssid)
            SpecRow("Frequency", "${network.frequencyMhz} MHz")
            SpecRow("Signal Quality", "${network.signalQualityPercent}%")
            if (active != null) {
                SpecRow("Local IP", active.localIp, valueColor = CyanPrimary)
                SpecRow("Gateway", active.gatewayIp ?: "Unknown", valueColor = ElectricBlue)
                SpecRow("Subnet", "${active.subnetCidr} (${active.subnetMask})")
                if (active.dnsServers.isNotEmpty()) {
                    SpecRow("DNS", active.dnsServers.joinToString(", "))
                }
                if (active.linkSpeedMbps != null) {
                    SpecRow("Link Speed", "${active.linkSpeedMbps} Mbps", valueColor = EmeraldOnline)
                }
            }
        }
    }
}

@Composable
private fun SpecRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = valueColor)
    }
}

@Composable
private fun DeviceCard(
    device: NetworkDevice,
    onClick: () -> Unit
) {
    val accent = deviceTypeColor(device.deviceType)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SlateSurfaceElevated)
            .border(
                1.dp,
                if (device.isGateway) CyanPrimary.copy(alpha = 0.45f) else SlateBorder,
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("device_card_${device.ip}"),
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
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = deviceTypeIcon(device.deviceType),
                    contentDescription = device.deviceType.label,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = device.effectiveName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (device.isLocalDevice) {
                        MonoPill(text = "YOU", bgColor = EmeraldContainer, textColor = EmeraldOnline)
                    } else if (device.isGateway) {
                        MonoPill(text = "GW", bgColor = CyanContainer, textColor = CyanPrimary)
                    } else if (device.isNewDevice) {
                        MonoPill(text = "NEW", bgColor = AmberContainer, textColor = AmberWarn)
                    } else if (device.isTrusted) {
                        MonoPill(text = "OK", bgColor = EmeraldContainer, textColor = EmeraldOnline)
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = device.ip,
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPrimary
                    )
                    if (!device.vendor.isNullOrBlank()) {
                        Text(
                            text = device.vendor,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (device.latencyMs != null) {
                        Text(
                            text = "${device.latencyMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                contentDescription = "Inspect device ports",
                tint = TextTertiary,
                modifier = Modifier.size(14.dp)
            )
        }

        // Open ports & services preview strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonoPill(
                text = "${device.openPorts.size} ports",
                bgColor = if (device.openPorts.isNotEmpty()) AmberContainer else SlateSurface,
                textColor = if (device.openPorts.isNotEmpty()) AmberWarn else TextSecondary
            )
            if (device.services.isNotEmpty()) {
                MonoPill(
                    text = "${device.services.size} svc",
                    bgColor = BlueContainer,
                    textColor = ElectricBlue
                )
            }
            device.openPorts.take(3).forEach { port ->
                MonoPill(
                    text = "${port.port}/${port.serviceName}",
                    bgColor = ObsidianBg.copy(alpha = 0.6f),
                    textColor = TextPrimary
                )
            }
            if (device.openPorts.size > 3) {
                Text(
                    text = "+${device.openPorts.size - 3}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}
