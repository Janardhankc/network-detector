package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AlertSeverity
import com.example.data.LanChatMessage
import com.example.data.LanMessageType
import com.example.data.NetworkAlertEvent
import com.example.data.SpeedTestPhase
import com.example.ui.NetworkUiState
import com.example.ui.components.KpiTile
import com.example.ui.components.MonoPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.VioletService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ToolsTab(val label: String) {
    ALERTS("Alerts"),
    CHAT("LAN Chat"),
    SPEED("Speed Test"),
    DIAGNOSTICS("Diagnostics"),
    WOL("Wake-on-LAN"),
    EXPORT("Export")
}

@Composable
fun ToolsScreen(
    state: NetworkUiState,
    onConsumeRequestedTab: () -> Unit,
    onToggleAlerts: () -> Unit,
    onClearAlerts: () -> Unit,
    onSetChatTarget: (String) -> Unit,
    onSendLanChat: (String, LanMessageType) -> Unit,
    onRunSpeedTest: () -> Unit,
    onUpdateDiagTarget: (String) -> Unit,
    onRunPing: (String) -> Unit,
    onRunTraceroute: (String) -> Unit,
    onRunDnsLookup: (String) -> Unit,
    onSendWol: (String) -> Unit,
    onShareTextReport: () -> Unit,
    onShareCsvReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(ToolsTab.ALERTS) }
    var wolMacInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(state.requestedToolsTabName) {
        val req = state.requestedToolsTabName
        if (req != null) {
            ToolsTab.entries.firstOrNull { it.name == req }?.let { activeTab = it }
            onConsumeRequestedTab()
        }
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
                        listOf(VioletService.copy(alpha = 0.14f), Color.Transparent)
                    )
                )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Network Tools",
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Alerts, LAN Chat, Speed Test, Diagnostics & WoL",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ToolsTab.entries) { tab ->
                            val selected = tab == activeTab
                            val badge = if (tab == ToolsTab.ALERTS && state.alertEvents.isNotEmpty()) {
                                " (${state.alertEvents.size})"
                            } else ""
                            FilterChip(
                                selected = selected,
                                onClick = { activeTab = tab },
                                label = { Text("${tab.label}$badge", style = MaterialTheme.typography.labelLarge) },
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
                                modifier = Modifier.testTag("tools_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                ToolsTab.ALERTS -> {
                    item {
                        AlertsSection(
                            alertsEnabled = state.alertsEnabled,
                            alerts = state.alertEvents,
                            onToggleAlerts = onToggleAlerts,
                            onClearAlerts = onClearAlerts
                        )
                    }
                }

                ToolsTab.CHAT -> {
                    item {
                        LanChatSection(
                            state = state,
                            onSetTarget = onSetChatTarget,
                            onSend = onSendLanChat
                        )
                    }
                }

                ToolsTab.SPEED -> {
                    item {
                        SpeedTestSection(
                            state = state,
                            onRunSpeedTest = onRunSpeedTest
                        )
                    }
                }

                ToolsTab.DIAGNOSTICS -> {
                    item {
                        DiagnosticsSection(
                            state = state,
                            onTargetChange = onUpdateDiagTarget,
                            onRunPing = onRunPing,
                            onRunTraceroute = onRunTraceroute,
                            onRunDnsLookup = onRunDnsLookup
                        )
                    }
                }

                ToolsTab.WOL -> {
                    item {
                        WakeOnLanSection(
                            macInput = wolMacInput,
                            onMacChange = { wolMacInput = it },
                            resultMessage = state.wolResultMessage,
                            isSending = state.isSendingWol,
                            onSend = { onSendWol(wolMacInput) },
                            knownDevicesWithMac = state.devices.filter {
                                !it.macHint.isNullOrBlank() && it.macHint.contains(":")
                            },
                            onPickMac = { wolMacInput = it }
                        )
                    }
                }

                ToolsTab.EXPORT -> {
                    item {
                        ExportReportSection(
                            deviceCount = state.devices.size,
                            networkCount = state.networks.size,
                            portCount = state.totalVisiblePorts,
                            onShareText = onShareTextReport,
                            onShareCsv = onShareCsvReport
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun AlertsSection(
    alertsEnabled: Boolean,
    alerts: List<NetworkAlertEvent>,
    onToggleAlerts: () -> Unit,
    onClearAlerts: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SlateSurface)
                .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("Push Alerts", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("Notify on new devices, risky ports & LAN alerts", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
            Switch(
                checked = alertsEnabled,
                onCheckedChange = { onToggleAlerts() },
                modifier = Modifier.testTag("alerts_toggle_switch")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Alert History (${alerts.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            if (alerts.isNotEmpty()) {
                OutlinedButton(
                    onClick = onClearAlerts,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("clear_alerts_button")
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp), tint = TextSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        if (alerts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "No alerts yet. New unknown devices, critical open ports (e.g., Telnet, RDP, ADB), and incoming LAN Alerts will appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
            alerts.forEach { alert ->
                val (bg, accent) = when (alert.severity) {
                    AlertSeverity.CRITICAL -> CoralContainer.copy(alpha = 0.7f) to CoralAlert
                    AlertSeverity.WARNING -> AmberContainer.copy(alpha = 0.7f) to AmberWarn
                    AlertSeverity.INFO -> SlateSurface to ElectricBlue
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(alert.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(timeFmt.format(Date(alert.timestampMs)), style = MaterialTheme.typography.labelSmall, color = accent)
                    }
                    Text(alert.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun LanChatSection(
    state: NetworkUiState,
    onSetTarget: (String) -> Unit,
    onSend: (String, LanMessageType) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf("") }
    val timeFmt = SimpleDateFormat("HH:mm", Locale.US)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SlateSurface)
                .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Peer-to-Peer LAN Chat & Alert", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
                text = "Works offline over Wi-Fi (UDP 45678). Messages reach any device on this network running Network Detector.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            // Target selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    val selected = state.chatTargetIp == "BROADCAST"
                    FilterChip(
                        selected = selected,
                        onClick = { onSetTarget("BROADCAST") },
                        label = { Text("Everyone (Broadcast)", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = CyanPrimary
                        )
                    )
                }
                items(state.devices.filter { !it.isLocalDevice }, key = { it.ip }) { dev ->
                    val selected = state.chatTargetIp == dev.ip
                    FilterChip(
                        selected = selected,
                        onClick = { onSetTarget(dev.ip) },
                        label = { Text("${dev.effectiveName} (${dev.ip.substringAfterLast(".")})", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = CyanPrimary
                        )
                    )
                }
            }
        }

        // Messages list
        if (state.chatMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                    .padding(20.dp)
            ) {
                Text(
                    text = "No LAN messages yet. Send a chat message or a loud Alert broadcast to nearby devices on this Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            state.chatMessages.forEach { msg ->
                LanChatBubble(msg, timeFmt.format(Date(msg.timestampMs)))
            }
        }

        // Composer
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Type message or alert…", color = TextTertiary) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanPrimary,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lan_chat_input")
                )
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSend(draft, LanMessageType.CHAT)
                            draft = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CyanPrimary)
                        .testTag("lan_chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send chat", tint = ObsidianBg)
                }
            }

            OutlinedButton(
                onClick = {
                    val alertText = draft.ifBlank { "Heads up — please check your device on this Wi-Fi network." }
                    onSend(alertText, LanMessageType.ALERT)
                    draft = ""
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lan_send_alert_button")
            ) {
                Icon(Icons.Rounded.Campaign, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (state.chatTargetIp == "BROADCAST") "Broadcast High-Priority Alert" else "Send Alert to ${state.chatTargetIp}",
                    color = CoralAlert,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (!state.chatErrorMessage.isNullOrBlank()) {
                Text(state.chatErrorMessage, style = MaterialTheme.typography.labelSmall, color = CoralAlert)
            }
        }
    }
}

@Composable
private fun LanChatBubble(msg: LanChatMessage, timeStr: String) {
    val isAlert = msg.type == LanMessageType.ALERT
    val bg = when {
        isAlert -> CoralContainer.copy(alpha = 0.75f)
        msg.isOutgoing -> CyanContainer.copy(alpha = 0.65f)
        else -> SlateSurfaceElevated
    }
    val border = when {
        isAlert -> CoralAlert.copy(alpha = 0.6f)
        msg.isOutgoing -> CyanPrimary.copy(alpha = 0.45f)
        else -> SlateBorder
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = buildString {
                    if (isAlert) append("ALERT · ")
                    append(if (msg.isOutgoing) "You → ${if (msg.targetIp == "BROADCAST") "All" else msg.targetIp}" else "${msg.senderName} (${msg.senderIp})")
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isAlert) CoralAlert else if (msg.isOutgoing) CyanPrimary else ElectricBlue
            )
            Text(timeStr, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    }
}

@Composable
private fun SpeedTestSection(
    state: NetworkUiState,
    onRunSpeedTest: () -> Unit
) {
    val speed = state.speedTest
    val isRunning = speed.phase == SpeedTestPhase.PING ||
        speed.phase == SpeedTestPhase.DOWNLOAD ||
        speed.phase == SpeedTestPhase.UPLOAD
    val saved = state.lastSpeedTest

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SlateSurface)
                .border(1.dp, SlateBorder, RoundedCornerShape(20.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = null,
                tint = CyanPrimary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = if (isRunning) {
                    "${"%.1f".format(speed.currentMbps)} Mbps"
                } else if (speed.phase == SpeedTestPhase.DONE) {
                    "${"%.1f".format(speed.downloadMbps)} Mbps"
                } else if (saved != null) {
                    "${"%.1f".format(saved.downloadMbps)} Mbps"
                } else {
                    "Ready to Test"
                },
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            Text(
                text = speed.phase.label,
                style = MaterialTheme.typography.labelMedium,
                color = when (speed.phase) {
                    SpeedTestPhase.ERROR -> CoralAlert
                    SpeedTestPhase.DONE -> EmeraldOnline
                    SpeedTestPhase.IDLE -> TextSecondary
                    else -> ElectricBlue
                }
            )
            if (isRunning) {
                LinearProgressIndicator(
                    progress = { speed.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = CyanPrimary,
                    trackColor = SlateBorder
                )
            }
            if (!speed.errorMessage.isNullOrBlank()) {
                Text(speed.errorMessage, style = MaterialTheme.typography.bodySmall, color = CoralAlert)
            }
            Button(
                onClick = onRunSpeedTest,
                enabled = !isRunning,
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                modifier = Modifier.testTag("run_speed_test_button")
            ) {
                if (isRunning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyanPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Testing…")
                } else {
                    Text("Start Speed Test", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        val dl = if (speed.downloadMbps > 0) speed.downloadMbps else saved?.downloadMbps ?: 0.0
        val ul = if (speed.uploadMbps > 0) speed.uploadMbps else saved?.uploadMbps ?: 0.0
        val ping = if (speed.pingMs > 0) speed.pingMs else saved?.pingMs ?: 0L
        val jitter = if (speed.jitterMs > 0) speed.jitterMs else saved?.jitterMs ?: 0L

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiTile("Download", if (dl > 0) "${"%.1f".format(dl)}" else "—", CyanPrimary, Modifier.weight(1f))
            KpiTile("Upload", if (ul > 0) "${"%.1f".format(ul)}" else "—", ElectricBlue, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiTile("Ping", if (ping > 0) "${ping} ms" else "—", EmeraldOnline, Modifier.weight(1f))
            KpiTile("Jitter", if (jitter > 0) "${jitter} ms" else "—", AmberWarn, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DiagnosticsSection(
    state: NetworkUiState,
    onTargetChange: (String) -> Unit,
    onRunPing: (String) -> Unit,
    onRunTraceroute: (String) -> Unit,
    onRunDnsLookup: (String) -> Unit
) {
    val target = state.diagTarget

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = target,
            onValueChange = onTargetChange,
            label = { Text("IP or Domain (e.g. 8.8.8.8 or google.com)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPrimary,
                unfocusedBorderColor = SlateBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("diag_target_input")
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onRunPing(target) },
                enabled = !state.isRunningDiag && target.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("diag_ping_button")
            ) {
                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Ping", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { onRunTraceroute(target) },
                enabled = !state.isRunningDiag && target.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("diag_trace_button")
            ) {
                Icon(Icons.Rounded.Route, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Trace", color = ElectricBlue, style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = { onRunDnsLookup(target) },
                enabled = !state.isRunningDiag && target.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("diag_dns_button")
            ) {
                Icon(Icons.Rounded.Dns, contentDescription = null, tint = VioletService, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("DNS", color = VioletService, style = MaterialTheme.typography.labelLarge)
            }
        }

        AnimatedVisibility(visible = state.isRunningDiag) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyanPrimary)
                Text("Running diagnostic probe…", style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
            }
        }

        state.pingSummary?.let { ping ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Ping · ${ping.host}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    MonoPill(text = "${ping.lossPercent}% loss", textColor = if (ping.lossPercent == 0) EmeraldOnline else CoralAlert)
                }
                Text(
                    text = "Min ${ping.minMs?.let { "%.1f ms".format(it) } ?: "—"} · Avg ${ping.avgMs?.let { "%.1f ms".format(it) } ?: "—"} · Max ${ping.maxMs?.let { "%.1f ms".format(it) } ?: "—"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanPrimary
                )
                ping.replies.forEach { r ->
                    Text(
                        text = "#${r.seq}  ${r.rttMs?.let { "%.1f ms".format(it) } ?: "TIMEOUT"}  (${r.targetIp})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (r.success) TextPrimary else CoralAlert
                    )
                }
            }
        }

        if (state.tracerouteHops.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Traceroute Hops", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                state.tracerouteHops.forEach { hop ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "${hop.ttl}.  ${hop.hostname ?: hop.hopIp ?: "* * *"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hop.reachedTarget) EmeraldOnline else if (hop.hopIp != null) TextPrimary else TextTertiary
                        )
                        Text(hop.rttMs?.let { "%.1f ms".format(it) } ?: "—", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                    }
                }
            }
        }

        state.dnsResult?.let { dns ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("DNS · ${dns.query}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    MonoPill(text = "${dns.latencyMs} ms", textColor = VioletService)
                }
                if (!dns.error.isNullOrBlank()) {
                    Text(dns.error, style = MaterialTheme.typography.bodySmall, color = CoralAlert)
                } else {
                    if (!dns.reverseHostname.isNullOrBlank()) {
                        Text("PTR: ${dns.reverseHostname}", style = MaterialTheme.typography.labelMedium, color = ElectricBlue)
                    }
                    dns.addresses.forEach { addr ->
                        Text("→ $addr", style = MaterialTheme.typography.labelMedium, color = CyanPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun WakeOnLanSection(
    macInput: String,
    onMacChange: (String) -> Unit,
    resultMessage: String?,
    isSending: Boolean,
    onSend: () -> Unit,
    knownDevicesWithMac: List<com.example.data.NetworkDevice>,
    onPickMac: (String) -> Unit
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Wake-on-LAN (Magic Packet)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Text(
            text = "Send a UDP magic packet (ports 9 & 7) to wake a sleeping PC, NAS, or server on your LAN.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        OutlinedTextField(
            value = macInput,
            onValueChange = onMacChange,
            label = { Text("Target MAC Address (AA:BB:CC:DD:EE:FF)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CyanPrimary,
                unfocusedBorderColor = SlateBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier.fillMaxWidth().testTag("wol_mac_input")
        )
        if (knownDevicesWithMac.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(knownDevicesWithMac, key = { it.ip }) { dev ->
                    FilterChip(
                        selected = macInput.equals(dev.macHint, ignoreCase = true),
                        onClick = { dev.macHint?.let(onPickMac) },
                        label = { Text("${dev.effectiveName} (${dev.ip})", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
        Button(
            onClick = onSend,
            enabled = !isSending && macInput.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("wol_send_button")
        ) {
            Text(if (isSending) "Sending Magic Packet…" else "Send Wake Packet", style = MaterialTheme.typography.labelLarge)
        }
        if (!resultMessage.isNullOrBlank()) {
            Text(
                text = resultMessage,
                style = MaterialTheme.typography.labelMedium,
                color = if (resultMessage.startsWith("Magic packet")) EmeraldOnline else CoralAlert
            )
        }
    }
}

@Composable
private fun ExportReportSection(
    deviceCount: Int,
    networkCount: Int,
    portCount: Int,
    onShareText: () -> Unit,
    onShareCsv: () -> Unit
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Export Scan Report", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Text(
            text = "Includes $networkCount Wi-Fi networks, $deviceCount LAN devices (with custom labels, vendors, and trust flags), and $portCount open ports.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onShareText,
                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = ObsidianBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("export_text_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Text Report", style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onShareCsv,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("export_csv_button")
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("CSV Sheet", color = ElectricBlue, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
