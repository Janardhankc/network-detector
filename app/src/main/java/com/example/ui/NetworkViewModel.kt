package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveConnectionInfo
import com.example.data.AdvertisedService
import com.example.data.AlertSeverity
import com.example.data.AppScreen
import com.example.data.DeviceRegistry
import com.example.data.DiagnosticsEngine
import com.example.data.DnsLookupResult
import com.example.data.LanChatEngine
import com.example.data.LanChatMessage
import com.example.data.LanMessageType
import com.example.data.NetworkAlertEvent
import com.example.data.NetworkAlertNotifier
import com.example.data.NetworkDevice
import com.example.data.NetworkFilter
import com.example.data.OpenPortInfo
import com.example.data.OuiVendorLookup
import com.example.data.PingSummary
import com.example.data.PortCatalog
import com.example.data.PortRisk
import com.example.data.SavedSpeedTest
import com.example.data.SpeedTestEngine
import com.example.data.SpeedTestState
import com.example.data.SubnetDeviceScanner
import com.example.data.TracerouteHop
import com.example.data.WifiNetworkInfo
import com.example.data.WifiScanner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NetworkUiState(
    val currentScreen: AppScreen = AppScreen.Networks,
    val backStack: List<AppScreen> = emptyList(),
    val hasPermissions: Boolean = false,
    val isWifiEnabled: Boolean = true,
    val activeConnection: ActiveConnectionInfo? = null,
    val networks: List<WifiNetworkInfo> = emptyList(),
    val selectedFilter: NetworkFilter = NetworkFilter.ALL,
    val isScanningWifi: Boolean = false,
    val devices: List<NetworkDevice> = emptyList(),
    val isScanningSubnet: Boolean = false,
    val subnetScannedCount: Int = 0,
    val subnetTotalCount: Int = 0,
    val deviceSearchQuery: String = "",
    val isScanningPorts: Boolean = false,
    val portScanProgress: Float = 0f,
    val portScanModeLabel: String = "",
    val customPortResult: String? = null,
    val isCheckingCustomPort: Boolean = false,
    val lastScanTimestampMs: Long? = null,
    // Analyzer state
    val signalHistoryDbm: List<Int> = emptyList(),
    // Speed test state
    val speedTest: SpeedTestState = SpeedTestState(),
    val lastSpeedTest: SavedSpeedTest? = null,
    // Diagnostics state
    val diagTarget: String = "8.8.8.8",
    val isRunningDiag: Boolean = false,
    val pingSummary: PingSummary? = null,
    val tracerouteHops: List<TracerouteHop> = emptyList(),
    val dnsResult: DnsLookupResult? = null,
    // Wake-on-LAN state
    val isSendingWol: Boolean = false,
    val wolResultMessage: String? = null,
    // Alerts state
    val alertsEnabled: Boolean = true,
    val alertEvents: List<NetworkAlertEvent> = emptyList(),
    // LAN Chat state
    val chatMessages: List<LanChatMessage> = emptyList(),
    val chatTargetIp: String = "BROADCAST",
    val chatErrorMessage: String? = null,
    val requestedToolsTabName: String? = null
) {
    val filteredNetworks: List<WifiNetworkInfo>
        get() = when (selectedFilter) {
            NetworkFilter.ALL -> networks
            NetworkFilter.BAND_24 -> networks.filter { it.bandLabel == "2.4 GHz" }
            NetworkFilter.BAND_5 -> networks.filter { it.bandLabel == "5 GHz" || it.bandLabel == "6 GHz" }
            NetworkFilter.OPEN -> networks.filter { it.isOpen }
        }

    val filteredDevices: List<NetworkDevice>
        get() {
            val q = deviceSearchQuery.trim().lowercase()
            if (q.isEmpty()) return devices
            return devices.filter { d ->
                d.effectiveName.lowercase().contains(q) ||
                    d.displayName.lowercase().contains(q) ||
                    d.ip.contains(q) ||
                    (d.vendor?.lowercase()?.contains(q) == true) ||
                    d.deviceType.label.lowercase().contains(q) ||
                    d.openPorts.any { it.port.toString().contains(q) || it.serviceName.lowercase().contains(q) } ||
                    d.services.any { it.serviceName.lowercase().contains(q) }
            }
        }

    val totalVisiblePorts: Int get() = devices.sumOf { it.openPorts.size }
    val totalAdvertisedServices: Int get() = devices.sumOf { it.services.size }
    val newDevicesCount: Int get() = devices.count { it.isNewDevice }
}

class NetworkViewModel(application: Application) : AndroidViewModel(application) {

    private val wifiScanner = WifiScanner(application)
    private val subnetScanner = SubnetDeviceScanner(application)
    private val registry = DeviceRegistry(application)
    private val speedTestEngine = SpeedTestEngine()
    private val alertNotifier = NetworkAlertNotifier(application)
    private val lanChatEngine = LanChatEngine()

    private val _uiState = MutableStateFlow(
        NetworkUiState(lastSpeedTest = registry.loadLastSpeedTest())
    )
    val uiState: StateFlow<NetworkUiState> = _uiState.asStateFlow()

    private val notifiedAlertKeys = mutableSetOf<String>()

    private var subnetScanJob: Job? = null
    private var portScanJob: Job? = null
    private var wifiObserveJob: Job? = null
    private var speedJob: Job? = null
    private var diagJob: Job? = null
    private var chatListenJob: Job? = null

    init {
        wifiObserveJob = viewModelScope.launch {
            wifiScanner.observeScanComplete().collect {
                refreshWifiResults(markComplete = true)
            }
        }
        chatListenJob = viewModelScope.launch {
            lanChatEngine.startListening(
                localIpProvider = { _uiState.value.activeConnection?.localIp.orEmpty() },
                onMessageReceived = { msg ->
                    _uiState.update { state ->
                        val updated = (state.chatMessages + msg).takeLast(100)
                        state.copy(chatMessages = updated)
                    }
                    if (msg.type == LanMessageType.ALERT) {
                        recordAndNotifyAlert(
                            NetworkAlertEvent(
                                id = "chat_alert_${msg.id}",
                                title = "LAN Alert from ${msg.senderName}",
                                message = "${msg.text} (${msg.senderIp})",
                                severity = AlertSeverity.CRITICAL,
                                sourceIp = msg.senderIp
                            )
                        )
                    } else if (_uiState.value.alertsEnabled) {
                        recordAndNotifyAlert(
                            NetworkAlertEvent(
                                id = "chat_msg_${msg.id}",
                                title = "LAN Message from ${msg.senderName}",
                                message = msg.text,
                                severity = AlertSeverity.INFO,
                                sourceIp = msg.senderIp
                            )
                        )
                    }
                }
            )
        }
    }

    private fun recordAndNotifyAlert(event: NetworkAlertEvent) {
        if (!notifiedAlertKeys.add(event.id)) return
        _uiState.update { state ->
            state.copy(alertEvents = (listOf(event) + state.alertEvents).take(50))
        }
        if (_uiState.value.alertsEnabled) {
            alertNotifier.postNotification(event)
        }
    }

    fun toggleAlertsEnabled() {
        _uiState.update { it.copy(alertsEnabled = !it.alertsEnabled) }
    }

    fun clearAlerts() {
        notifiedAlertKeys.clear()
        _uiState.update { it.copy(alertEvents = emptyList()) }
    }

    fun consumeRequestedToolsTab() {
        _uiState.update { it.copy(requestedToolsTabName = null) }
    }

    fun openLanChatForHost(ip: String) {
        _uiState.update {
            it.copy(
                chatTargetIp = ip,
                currentScreen = AppScreen.Tools,
                backStack = emptyList(),
                requestedToolsTabName = "CHAT"
            )
        }
    }

    fun setChatTargetIp(targetIp: String) {
        _uiState.update { it.copy(chatTargetIp = targetIp, chatErrorMessage = null) }
    }

    fun sendLanChat(text: String, type: LanMessageType) {
        viewModelScope.launch {
            val active = _uiState.value.activeConnection
            val target = _uiState.value.chatTargetIp
            val broadcast = DiagnosticsEngine.computeBroadcastAddress(active)
            val result = lanChatEngine.sendMessage(
                text = text,
                type = type,
                targetIp = target,
                broadcastIp = broadcast,
                localIp = active?.localIp ?: "Local"
            )
            result.onSuccess { msg ->
                _uiState.update { state ->
                    state.copy(
                        chatMessages = (state.chatMessages + msg).takeLast(100),
                        chatErrorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(chatErrorMessage = err.message ?: "Failed to send message.") }
            }
        }
    }

    fun onPermissionsResult(granted: Boolean) {
        _uiState.update { it.copy(hasPermissions = granted) }
        refreshWifiAndAutoScan()
    }

    fun refreshWifiAndAutoScan() {
        val enabled = wifiScanner.isWifiEnabled()
        val active = wifiScanner.readActiveConnection()
        val nearby = wifiScanner.readNearbyNetworks(active)

        _uiState.update {
            it.copy(
                isWifiEnabled = enabled,
                activeConnection = active,
                networks = nearby,
                lastScanTimestampMs = System.currentTimeMillis()
            )
        }

        if (_uiState.value.hasPermissions && enabled) {
            triggerWifiScan()
        }
        if (active.hasActiveLan && _uiState.value.devices.isEmpty() && !_uiState.value.isScanningSubnet) {
            startSubnetScan()
        }
    }

    fun triggerWifiScan() {
        _uiState.update { it.copy(isScanningWifi = true, isWifiEnabled = wifiScanner.isWifiEnabled()) }
        val started = wifiScanner.triggerScan()
        refreshWifiResults(markComplete = !started)
    }

    private fun refreshWifiResults(markComplete: Boolean) {
        val active = wifiScanner.readActiveConnection()
        val nearby = wifiScanner.readNearbyNetworks(active)
        _uiState.update {
            it.copy(
                isWifiEnabled = wifiScanner.isWifiEnabled(),
                activeConnection = active,
                networks = nearby,
                isScanningWifi = if (markComplete) false else it.isScanningWifi,
                lastScanTimestampMs = System.currentTimeMillis()
            )
        }
    }

    fun sampleSignalStrength() {
        val active = wifiScanner.readActiveConnection()
        val rssi = active.rssiDbm
        _uiState.update { state ->
            val updatedHistory = if (rssi != null) {
                (state.signalHistoryDbm + rssi).takeLast(30)
            } else {
                state.signalHistoryDbm
            }
            state.copy(
                activeConnection = active,
                signalHistoryDbm = updatedHistory
            )
        }
    }

    fun selectFilter(filter: NetworkFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun updateDeviceSearchQuery(query: String) {
        _uiState.update { it.copy(deviceSearchQuery = query) }
    }

    fun selectTopLevelTab(tab: AppScreen) {
        _uiState.update {
            it.copy(
                currentScreen = tab,
                backStack = emptyList(),
                customPortResult = null
            )
        }
    }

    fun openNetwork(networkId: String) {
        val current = _uiState.value.currentScreen
        _uiState.update {
            it.copy(
                backStack = it.backStack + current,
                currentScreen = AppScreen.NetworkDetail(networkId)
            )
        }
        val target = _uiState.value.networks.firstOrNull { it.id == networkId }
        if (target?.isConnected == true && _uiState.value.devices.isEmpty() && !_uiState.value.isScanningSubnet) {
            startSubnetScan()
        }
    }

    fun openDevice(ip: String) {
        val current = _uiState.value.currentScreen
        _uiState.update {
            it.copy(
                backStack = it.backStack + current,
                currentScreen = AppScreen.DeviceDetail(ip),
                customPortResult = null
            )
        }
    }

    fun openDiagnosticsForHost(host: String) {
        _uiState.update {
            it.copy(
                diagTarget = host,
                currentScreen = AppScreen.Tools,
                backStack = emptyList(),
                pingSummary = null,
                tracerouteHops = emptyList(),
                dnsResult = null,
                requestedToolsTabName = "DIAGNOSTICS"
            )
        }
        runPing(host)
    }

    fun navigateBack(): Boolean {
        val stack = _uiState.value.backStack
        if (stack.isEmpty()) return false
        portScanJob?.cancel()
        val previous = stack.last()
        _uiState.update {
            it.copy(
                currentScreen = previous,
                backStack = stack.dropLast(1),
                isScanningPorts = false,
                portScanProgress = 0f,
                customPortResult = null
            )
        }
        return true
    }

    private fun enrichDevice(device: NetworkDevice): NetworkDevice {
        val vendor = device.vendor ?: OuiVendorLookup.lookup(device.macHint)
        val customLabel = registry.getLabel(device.ip, device.macHint)
        val isTrusted = device.isLocalDevice || device.isGateway || registry.isTrusted(device.ip, device.macHint)
        val wasSeen = registry.wasSeenBefore(device.ip, device.macHint)
        registry.markSeen(device.ip, device.macHint)
        val isNew = !device.isLocalDevice && !device.isGateway && !isTrusted && !wasSeen
        val enriched = device.copy(
            vendor = vendor,
            customLabel = customLabel,
            isTrusted = isTrusted,
            isNewDevice = isNew
        )
        if (isNew) {
            recordAndNotifyAlert(
                NetworkAlertEvent(
                    id = "new_dev_${device.ip}",
                    title = "New Device on Network",
                    message = "${enriched.effectiveName} (${device.ip}) joined the Wi-Fi subnet.",
                    severity = AlertSeverity.WARNING,
                    sourceIp = device.ip
                )
            )
        }
        return enriched
    }

    private fun checkRiskyPortAlert(ip: String, portInfo: OpenPortInfo) {
        if (portInfo.risk == PortRisk.CRITICAL) {
            val devName = _uiState.value.devices.firstOrNull { it.ip == ip }?.effectiveName ?: ip
            recordAndNotifyAlert(
                NetworkAlertEvent(
                    id = "risky_port_${ip}_${portInfo.port}",
                    title = "Critical Open Port Detected",
                    message = "$devName ($ip) exposes port ${portInfo.port} (${portInfo.serviceName}). ${portInfo.advice}",
                    severity = AlertSeverity.CRITICAL,
                    sourceIp = ip
                )
            )
        }
    }

    fun renameDevice(ip: String, newLabel: String) {
        val target = _uiState.value.devices.firstOrNull { it.ip == ip } ?: return
        registry.setLabel(ip, target.macHint, newLabel)
        val clean = newLabel.trim().takeIf { it.isNotEmpty() }
        _uiState.update { state ->
            state.copy(
                devices = state.devices.map { d ->
                    if (d.ip == ip) d.copy(customLabel = clean) else d
                }
            )
        }
    }

    fun toggleTrustDevice(ip: String) {
        val target = _uiState.value.devices.firstOrNull { it.ip == ip } ?: return
        val newTrust = !target.isTrusted
        registry.setTrusted(ip, target.macHint, newTrust)
        _uiState.update { state ->
            state.copy(
                devices = state.devices.map { d ->
                    if (d.ip == ip) d.copy(isTrusted = newTrust, isNewDevice = if (newTrust) false else d.isNewDevice) else d
                }
            )
        }
    }

    fun startSubnetScan() {
        val active = wifiScanner.readActiveConnection()
        _uiState.update { it.copy(activeConnection = active) }
        if (!active.hasActiveLan || active.localIp == "—") return

        subnetScanJob?.cancel()
        _uiState.update {
            it.copy(
                isScanningSubnet = true,
                subnetScannedCount = 0,
                subnetTotalCount = 254,
                devices = emptyList()
            )
        }

        subnetScanner.startMdnsDiscovery { service ->
            mergeServiceIntoDevice(service)
        }

        subnetScanJob = viewModelScope.launch {
            try {
                subnetScanner.scanSubnet(
                    connection = active,
                    onProgress = { scanned, total ->
                        _uiState.update {
                            it.copy(
                                subnetScannedCount = scanned,
                                subnetTotalCount = total
                            )
                        }
                    },
                    onDeviceFound = { device ->
                        val enriched = enrichDevice(device)
                        mergeDiscoveredDevice(enriched)
                        enriched.openPorts.forEach { p -> checkRiskyPortAlert(enriched.ip, p) }
                    }
                )
            } finally {
                _uiState.update {
                    it.copy(
                        isScanningSubnet = false,
                        lastScanTimestampMs = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    fun stopSubnetScan() {
        subnetScanJob?.cancel()
        subnetScanner.stopMdnsDiscovery()
        _uiState.update { it.copy(isScanningSubnet = false) }
    }

    private fun mergeDiscoveredDevice(incoming: NetworkDevice) {
        _uiState.update { state ->
            val currentList = state.devices.toMutableList()
            val existingIdx = currentList.indexOfFirst { it.ip == incoming.ip }
            if (existingIdx >= 0) {
                val existing = currentList[existingIdx]
                val mergedPorts = (existing.openPorts + incoming.openPorts)
                    .distinctBy { it.port }
                    .sortedBy { it.port }
                val mergedServices = (existing.services + incoming.services)
                    .distinctBy { "${it.serviceName}:${it.port}" }
                currentList[existingIdx] = existing.copy(
                    displayName = if (existing.displayName.startsWith("Device ") && !incoming.displayName.startsWith("Device ")) incoming.displayName else existing.displayName,
                    customLabel = existing.customLabel ?: incoming.customLabel,
                    hostname = incoming.hostname ?: existing.hostname,
                    vendor = existing.vendor ?: incoming.vendor,
                    latencyMs = incoming.latencyMs ?: existing.latencyMs,
                    openPorts = mergedPorts,
                    services = mergedServices
                )
            } else {
                currentList.add(incoming)
            }
            val sorted = currentList.sortedWith(
                compareByDescending<NetworkDevice> { it.isGateway }
                    .thenByDescending { it.isLocalDevice }
                    .thenByDescending { it.isNewDevice }
                    .thenByDescending { it.openPorts.size }
                    .thenBy { ipSortKey(it.ip) }
            )
            state.copy(devices = sorted)
        }
    }

    private fun mergeServiceIntoDevice(service: AdvertisedService) {
        _uiState.update { state ->
            val currentList = state.devices.toMutableList()
            val existingIdx = currentList.indexOfFirst { it.ip == service.hostIp }
            if (existingIdx >= 0) {
                val existing = currentList[existingIdx]
                val updatedServices = (existing.services + service)
                    .distinctBy { "${it.serviceName}:${it.port}" }
                val updatedName = if (existing.displayName.startsWith("Device ") && service.serviceName.isNotBlank()) {
                    service.serviceName
                } else {
                    existing.displayName
                }
                val newType = SubnetDeviceScanner.inferDeviceType(
                    isGateway = existing.isGateway,
                    isLocal = existing.isLocalDevice,
                    ports = existing.openPorts.map { it.port },
                    services = updatedServices,
                    hostname = existing.hostname
                )
                currentList[existingIdx] = existing.copy(
                    displayName = updatedName,
                    deviceType = newType,
                    services = updatedServices
                )
            } else {
                val inferredType = SubnetDeviceScanner.inferDeviceType(
                    isGateway = false,
                    isLocal = false,
                    ports = emptyList(),
                    services = listOf(service),
                    hostname = service.serviceName
                )
                val friendlyName = service.serviceName.ifBlank {
                    "Device ${service.hostIp.substringAfterLast(".")}"
                }
                currentList.add(
                    enrichDevice(
                        NetworkDevice(
                            ip = service.hostIp,
                            displayName = friendlyName,
                            hostname = null,
                            macHint = "Protected by Android",
                            deviceType = inferredType,
                            isGateway = state.activeConnection?.gatewayIp == service.hostIp,
                            isLocalDevice = state.activeConnection?.localIp == service.hostIp,
                            latencyMs = null,
                            openPorts = emptyList(),
                            services = listOf(service)
                        )
                    )
                )
            }
            val sorted = currentList.sortedWith(
                compareByDescending<NetworkDevice> { it.isGateway }
                    .thenByDescending { it.isLocalDevice }
                    .thenByDescending { it.isNewDevice }
                    .thenByDescending { it.openPorts.size }
                    .thenBy { ipSortKey(it.ip) }
            )
            state.copy(devices = sorted)
        }
    }

    fun scanDevicePorts(ip: String, deepScan: Boolean) {
        portScanJob?.cancel()
        val ports = if (deepScan) PortCatalog.deepScanPorts else PortCatalog.quickScanPorts
        _uiState.update {
            it.copy(
                isScanningPorts = true,
                portScanProgress = 0f,
                portScanModeLabel = if (deepScan) "Deep Scan (${ports.size} ports)" else "Quick Scan (${ports.size} ports)"
            )
        }

        portScanJob = viewModelScope.launch {
            try {
                val found = subnetScanner.scanDevicePorts(
                    ip = ip,
                    ports = ports,
                    onProgress = { scanned, total ->
                        _uiState.update {
                            it.copy(portScanProgress = scanned.toFloat() / total.coerceAtLeast(1))
                        }
                    },
                    onPortFound = { portInfo ->
                        addPortToDevice(ip, portInfo)
                        checkRiskyPortAlert(ip, portInfo)
                    }
                )
                _uiState.update { state ->
                    state.copy(
                        devices = state.devices.map { dev ->
                            if (dev.ip == ip) {
                                val merged = (dev.openPorts + found).distinctBy { it.port }.sortedBy { it.port }
                                dev.copy(openPorts = merged, portScanComplete = true)
                            } else dev
                        }
                    )
                }
            } finally {
                _uiState.update { it.copy(isScanningPorts = false, portScanProgress = 1f) }
            }
        }
    }

    fun stopPortScan() {
        portScanJob?.cancel()
        _uiState.update { it.copy(isScanningPorts = false) }
    }

    private fun addPortToDevice(ip: String, portInfo: OpenPortInfo) {
        _uiState.update { state ->
            state.copy(
                devices = state.devices.map { dev ->
                    if (dev.ip == ip) {
                        val merged = (dev.openPorts.filterNot { it.port == portInfo.port } + portInfo)
                            .sortedBy { it.port }
                        val updatedType = SubnetDeviceScanner.inferDeviceType(
                            isGateway = dev.isGateway,
                            isLocal = dev.isLocalDevice,
                            ports = merged.map { it.port },
                            services = dev.services,
                            hostname = dev.hostname
                        )
                        dev.copy(openPorts = merged, deviceType = updatedType)
                    } else dev
                }
            )
        }
    }

    fun checkCustomPort(ip: String, rawPort: String) {
        val portNum = rawPort.trim().toIntOrNull()
        if (portNum == null || portNum !in 1..65535) {
            _uiState.update { it.copy(customPortResult = "Enter a valid TCP port between 1 and 65535.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingCustomPort = true, customPortResult = null) }
            val result = subnetScanner.checkSinglePort(ip, portNum)
            if (result != null) {
                addPortToDevice(ip, result)
                checkRiskyPortAlert(ip, result)
                _uiState.update {
                    it.copy(
                        isCheckingCustomPort = false,
                        customPortResult = "OPEN — Port $portNum (${result.serviceName}) responded in ${result.latencyMs} ms."
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isCheckingCustomPort = false,
                        customPortResult = "CLOSED / FILTERED — Port $portNum did not accept a TCP connection."
                    )
                }
            }
        }
    }

    fun runSpeedTest() {
        speedJob?.cancel()
        speedJob = viewModelScope.launch {
            val saved = speedTestEngine.runSpeedTest { progressState ->
                _uiState.update { it.copy(speedTest = progressState) }
            }
            if (saved != null) {
                registry.saveLastSpeedTest(saved)
                _uiState.update { it.copy(lastSpeedTest = saved) }
            }
        }
    }

    fun updateDiagTarget(target: String) {
        _uiState.update { it.copy(diagTarget = target) }
    }

    fun runPing(host: String) {
        diagJob?.cancel()
        diagJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunningDiag = true, pingSummary = null) }
            val summary = DiagnosticsEngine.runPing(host, count = 5) { partial ->
                _uiState.update { state ->
                    val current = state.pingSummary?.replies.orEmpty()
                    state.copy(
                        pingSummary = PingSummary(
                            host = host,
                            replies = current + partial,
                            minMs = null,
                            avgMs = null,
                            maxMs = null,
                            lossPercent = 0
                        )
                    )
                }
            }
            _uiState.update { it.copy(isRunningDiag = false, pingSummary = summary) }
        }
    }

    fun runTraceroute(host: String) {
        diagJob?.cancel()
        diagJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunningDiag = true, tracerouteHops = emptyList()) }
            DiagnosticsEngine.runTraceroute(host) { hop ->
                _uiState.update { state ->
                    state.copy(tracerouteHops = state.tracerouteHops + hop)
                }
            }
            _uiState.update { it.copy(isRunningDiag = false) }
        }
    }

    fun runDnsLookup(query: String) {
        diagJob?.cancel()
        diagJob = viewModelScope.launch {
            _uiState.update { it.copy(isRunningDiag = true, dnsResult = null) }
            val res = DiagnosticsEngine.runDnsLookup(query)
            _uiState.update { it.copy(isRunningDiag = false, dnsResult = res) }
        }
    }

    fun sendWakeOnLan(mac: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingWol = true, wolResultMessage = null) }
            val broadcast = DiagnosticsEngine.computeBroadcastAddress(_uiState.value.activeConnection)
            val result = DiagnosticsEngine.sendWakeOnLan(mac, broadcast)
            _uiState.update {
                it.copy(
                    isSendingWol = false,
                    wolResultMessage = result.getOrElse { err -> err.message ?: "Failed to send packet." }
                )
            }
        }
    }

    fun buildTextReport(): String {
        val s = _uiState.value
        return DiagnosticsEngine.buildTextReport(s.activeConnection, s.networks, s.devices, s.lastSpeedTest)
    }

    fun buildCsvReport(): String {
        return DiagnosticsEngine.buildCsvReport(_uiState.value.devices)
    }

    override fun onCleared() {
        super.onCleared()
        subnetScanner.stopMdnsDiscovery()
        lanChatEngine.stopListening()
        subnetScanJob?.cancel()
        portScanJob?.cancel()
        wifiObserveJob?.cancel()
        speedJob?.cancel()
        diagJob?.cancel()
        chatListenJob?.cancel()
    }

    private fun ipSortKey(ip: String): Int {
        val parts = ip.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return Int.MAX_VALUE
        return (parts[0] shl 24) or (parts[1] shl 16) or (parts[2] shl 8) or parts[3]
    }
}
