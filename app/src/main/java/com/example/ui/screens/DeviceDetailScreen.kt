package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AdvertisedService
import com.example.data.NetworkDevice
import com.example.data.OpenPortInfo
import com.example.data.PortRisk
import com.example.ui.NetworkUiState
import com.example.ui.components.KpiTile
import com.example.ui.components.MonoPill
import com.example.ui.components.RiskBadge
import com.example.ui.components.deviceTypeColor
import com.example.ui.components.deviceTypeIcon
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BlueContainer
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
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletService

private val WEB_PORTS = setOf(80, 81, 443, 3000, 4443, 5000, 5001, 8000, 8008, 8080, 8081, 8090, 8123, 8443, 8888, 9000, 9090, 9443, 32400)
private val HTTPS_PORTS = setOf(443, 4443, 5001, 8443, 9443)

@Composable
fun DeviceDetailScreen(
    device: NetworkDevice?,
    state: NetworkUiState,
    onBack: () -> Unit,
    onQuickScan: () -> Unit,
    onDeepScan: () -> Unit,
    onStopPortScan: () -> Unit,
    onCheckCustomPort: (String) -> Unit,
    onRenameDevice: (String) -> Unit,
    onToggleTrust: () -> Unit,
    onOpenWebUrl: (String) -> Unit,
    onOpenDiagnostics: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var customPortInput by rememberSaveable { mutableStateOf("") }
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var renameDraft by rememberSaveable { mutableStateOf("") }

    if (device == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Device no longer in scan list.", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                Button(onClick = onBack) { Text("Back") }
            }
        }
        return
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = SlateSurfaceElevated,
            title = { Text("Rename Device", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Custom Label (e.g. Living Room TV)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_device_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameDevice(renameDraft)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                    modifier = Modifier.testTag("rename_device_save_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    val accent = deviceTypeColor(device.deviceType)
    val highRiskCount = device.openPorts.count { it.risk == PortRisk.HIGH || it.risk == PortRisk.CRITICAL }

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
                        listOf(accent.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top App Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("device_detail_back")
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
                            text = device.effectiveName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${device.ip} · ${device.deviceType.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                    IconButton(
                        onClick = {
                            renameDraft = device.customLabel ?: device.displayName
                            showRenameDialog = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rename_device_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename device", tint = CyanPrimary)
                    }
                }
            }

            // Device Identity Card
            item {
                DeviceIdentityCard(device = device, accent = accent)
            }

            // Quick Actions: Trust Toggle + Ping Diagnostics
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleTrust,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_trust_button")
                    ) {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = if (device.isTrusted) EmeraldOnline else AmberWarn,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (device.isTrusted) "Trusted Host" else "Mark Trusted",
                            color = if (device.isTrusted) EmeraldOnline else AmberWarn,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = { onOpenDiagnostics(device.ip) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("device_diagnostics_button")
                    ) {
                        Icon(
                            Icons.Rounded.NetworkCheck,
                            contentDescription = null,
                            tint = ElectricBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ping / Tools", color = ElectricBlue, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // KPI Metrics
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiTile(
                        label = "Open Ports",
                        value = device.openPorts.size.toString(),
                        accent = if (device.openPorts.isNotEmpty()) CyanPrimary else EmeraldOnline,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "Services",
                        value = device.services.size.toString(),
                        accent = VioletService,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = "High Risk",
                        value = highRiskCount.toString(),
                        accent = if (highRiskCount > 0) CoralAlert else EmeraldOnline,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Port Scan Action Buttons + Progress
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (state.isScanningPorts) {
                            OutlinedButton(
                                onClick = onStopPortScan,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("stop_port_scan_button")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Stop ${state.portScanModeLabel}", color = CoralAlert)
                            }
                        } else {
                            Button(
                                onClick = onQuickScan,
                                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_port_scan_button")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.quick_scan), style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = onDeepScan,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("deep_port_scan_button")
                            ) {
                                Icon(Icons.Rounded.Radar, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.deep_scan), color = ElectricBlue, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    AnimatedVisibility(visible = state.isScanningPorts) {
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
                                Text(state.portScanModeLabel, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                Text("${(state.portScanProgress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { state.portScanProgress.coerceIn(0f, 1f) },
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
            }

            // Open Ports Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.open_ports),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "${device.openPorts.size} visible",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            if (device.openPorts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SlateSurface)
                            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = EmeraldOnline, modifier = Modifier.size(30.dp))
                        Text(
                            text = if (device.portScanComplete) stringResource(R.string.no_open_ports) else "Tap Quick Scan or Deep Scan",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = if (device.portScanComplete) {
                                "No tested TCP ports accepted connections on ${device.ip}."
                            } else {
                                "Probe well-known TCP ports to reveal open services, banners, and risk ratings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(
                    items = device.openPorts,
                    key = { it.port }
                ) { port ->
                    OpenPortCard(
                        hostIp = device.ip,
                        port = port,
                        onOpenWebUrl = onOpenWebUrl
                    )
                }
            }

            // Advertised mDNS Services Section
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.advertised_services),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }

            if (device.services.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SlateSurface)
                            .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.no_services),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(
                    items = device.services,
                    key = { "${it.serviceName}_${it.port}_${it.serviceType}" }
                ) { svc ->
                    ServiceCard(service = svc)
                }
            }

            // Custom Port Tester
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.custom_port_check),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customPortInput,
                            onValueChange = { if (it.length <= 5 && it.all { ch -> ch.isDigit() }) customPortInput = it },
                            placeholder = { Text("e.g. 8080", color = TextTertiary) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanPrimary,
                                unfocusedBorderColor = SlateBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_port_input")
                        )
                        Button(
                            onClick = { onCheckCustomPort(customPortInput) },
                            enabled = !state.isCheckingCustomPort && customPortInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                            modifier = Modifier.testTag("custom_port_check_button")
                        ) {
                            if (state.isCheckingCustomPort) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianBg)
                            } else {
                                Text("Check", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    if (!state.customPortResult.isNullOrBlank()) {
                        val isOpen = state.customPortResult.startsWith("OPEN")
                        Text(
                            text = state.customPortResult,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isOpen) EmeraldOnline else AmberWarn
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun DeviceIdentityCard(
    device: NetworkDevice,
    accent: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SlateSurfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = deviceTypeIcon(device.deviceType),
                    contentDescription = device.deviceType.label,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.effectiveName,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = device.deviceType.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (device.isNewDevice) {
                MonoPill(text = "NEW", bgColor = AmberContainer, textColor = AmberWarn)
            } else if (device.latencyMs != null) {
                MonoPill(text = "${device.latencyMs} ms", bgColor = CyanContainer, textColor = CyanPrimary)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            InfoLine("IPv4 Address", device.ip, CyanPrimary)
            InfoLine("Hostname", device.hostname ?: "Not resolved", TextPrimary)
            if (!device.vendor.isNullOrBlank()) {
                InfoLine("Vendor (OUI)", device.vendor, EmeraldOnline)
            }
            InfoLine("MAC / BSSID", device.macHint ?: "Protected by Android", TextSecondary)
            InfoLine(
                "Role",
                when {
                    device.isGateway -> "Default Gateway / Router"
                    device.isLocalDevice -> "This Android Device"
                    else -> "LAN Client / Host"
                },
                ElectricBlue
            )
            if (!device.isLocalDevice && device.hostname.isNullOrBlank() && device.vendor.isNullOrBlank() && device.services.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Modern Android/iOS phones hide model names and randomize MAC addresses on Wi-Fi for privacy. Tap the edit icon above to assign a custom name.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OpenPortCard(
    hostIp: String,
    port: OpenPortInfo,
    onOpenWebUrl: (String) -> Unit
) {
    val isWebPort = port.port in WEB_PORTS
    val scheme = if (port.port in HTTPS_PORTS) "https" else "http"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(CyanContainer)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${port.port}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = CyanPrimary
                    )
                }
                Column {
                    Text(
                        text = port.serviceName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${port.protocol} · ${port.category} · ${port.latencyMs} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
            RiskBadge(risk = port.risk)
        }

        Text(
            text = port.description,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        if (!port.banner.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Banner: ${port.banner}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlue
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = port.advice,
                style = MaterialTheme.typography.bodySmall,
                color = when (port.risk) {
                    PortRisk.CRITICAL -> CoralAlert
                    PortRisk.HIGH -> AmberWarn
                    else -> TextTertiary
                },
                modifier = Modifier.weight(1f)
            )
            if (isWebPort) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { onOpenWebUrl("$scheme://$hostIp:${port.port}") },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("open_web_ui_${port.port}")
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Open UI", style = MaterialTheme.typography.labelSmall, color = CyanPrimary)
                }
            }
        }
    }
}

@Composable
private fun ServiceCard(service: AdvertisedService) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VioletContainer.copy(alpha = 0.55f))
            .border(1.dp, VioletService.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Dns, contentDescription = null, tint = VioletService, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = service.serviceName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            MonoPill(text = ":${service.port}", textColor = VioletService)
        }
        Text(
            text = service.serviceType,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        if (service.attributes.isNotEmpty()) {
            Text(
                text = service.attributes.entries.take(4).joinToString(" · ") { "${it.key}=${it.value}" },
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}
