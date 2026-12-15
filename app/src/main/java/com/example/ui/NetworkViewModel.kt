package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveConnectionInfo
import com.example.data.AdvertisedService
import com.example.data.AppScreen
import com.example.data.NetworkDevice
import com.example.data.NetworkFilter
import com.example.data.OpenPortInfo
import com.example.data.PortCatalog
import com.example.data.SubnetDeviceScanner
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
    val lastScanTimestampMs: Long? = null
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
                d.displayName.lowercase().contains(q) ||
                    d.ip.contains(q) ||
                    d.deviceType.label.lowercase().contains(q) ||
                    d.openPorts.any { it.port.toString().contains(q) || it.serviceName.lowercase().contains(q) } ||
                    d.services.any { it.serviceName.lowercase().contains(q) }
            }
        }

    val totalVisiblePorts: Int
        get() = devices.sumOf { it.openPorts.size }

    val totalAdvertisedServices: Int
        get() = devices.sumOf { it.services.size }
}

class NetworkViewModel(application: Application) : AndroidViewModel(application) {

    private val wifiScanner = WifiScanner(application)
    private val subnetScanner = SubnetDeviceScanner(application)

    private val _uiState = MutableStateFlow(NetworkUiState())
    val uiState: StateFlow<NetworkUiState> = _uiState.asStateFlow()

    private var subnetScanJob: Job? = null
    private var portScanJob: Job? = null
    private var wifiObserveJob: Job? = null

    init {
        wifiObserveJob = viewModelScope.launch {
            wifiScanner.observeScanComplete().collect {
                refreshWifiResults(markComplete = true)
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

        // Automatically scan LAN devices if connected and we haven't scanned yet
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

    fun selectFilter(filter: NetworkFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun updateDeviceSearchQuery(query: String) {
        _uiState.update { it.copy(deviceSearchQuery = query) }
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
                        mergeDiscoveredDevice(device)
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
                    hostname = incoming.hostname ?: existing.hostname,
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
                // Immediately surface mDNS hosts even if TCP probes did not hit them yet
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
            }
            val sorted = currentList.sortedWith(
                compareByDescending<NetworkDevice> { it.isGateway }
                    .thenByDescending { it.isLocalDevice }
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

    override fun onCleared() {
        super.onCleared()
        subnetScanner.stopMdnsDiscovery()
        subnetScanJob?.cancel()
        portScanJob?.cancel()
        wifiObserveJob?.cancel()
    }

    private fun ipSortKey(ip: String): Int {
        val parts = ip.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return Int.MAX_VALUE
        return (parts[0] shl 24) or (parts[1] shl 16) or (parts[2] shl 8) or parts[3]
    }
}
