package com.example.data

enum class PortRisk(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CRITICAL("Critical")
}

enum class DeviceType(val label: String) {
    ROUTER("Router / Gateway"),
    THIS_DEVICE("This Device"),
    COMPUTER("Computer"),
    PHONE("Mobile Device"),
    PRINTER("Printer"),
    MEDIA("Media / Cast"),
    SERVER("Server"),
    IOT("Smart / IoT"),
    UNKNOWN("Network Host")
}

enum class NetworkFilter(val label: String) {
    ALL("All"),
    BAND_24("2.4 GHz"),
    BAND_5("5 GHz"),
    OPEN("Open")
}

data class PortCatalogEntry(
    val port: Int,
    val protocol: String = "TCP",
    val serviceName: String,
    val category: String,
    val description: String,
    val risk: PortRisk,
    val advice: String
)

data class OpenPortInfo(
    val port: Int,
    val protocol: String = "TCP",
    val serviceName: String,
    val category: String,
    val description: String,
    val risk: PortRisk,
    val advice: String,
    val latencyMs: Long,
    val banner: String? = null
)

data class AdvertisedService(
    val serviceName: String,
    val serviceType: String,
    val port: Int,
    val hostIp: String,
    val attributes: Map<String, String> = emptyMap()
)

data class WifiNetworkInfo(
    val id: String,
    val ssid: String,
    val bssid: String,
    val frequencyMhz: Int,
    val bandLabel: String,
    val channel: Int,
    val rssiDbm: Int,
    val signalQualityPercent: Int,
    val security: String,
    val isOpen: Boolean,
    val isConnected: Boolean,
    val linkSpeedMbps: Int? = null,
    val capabilitiesRaw: String = ""
)

data class ActiveConnectionInfo(
    val ssid: String,
    val bssid: String,
    val localIp: String,
    val subnetMask: String,
    val prefixLength: Int,
    val subnetCidr: String,
    val gatewayIp: String?,
    val dnsServers: List<String>,
    val linkSpeedMbps: Int?,
    val frequencyMhz: Int?,
    val bandLabel: String,
    val channel: Int,
    val rssiDbm: Int?,
    val isWifiConnected: Boolean,
    val isEthernetConnected: Boolean
) {
    val hasActiveLan: Boolean get() = isWifiConnected || isEthernetConnected
}

data class NetworkDevice(
    val ip: String,
    val displayName: String,
    val customLabel: String? = null,
    val hostname: String?,
    val macHint: String?,
    val vendor: String? = null,
    val deviceType: DeviceType,
    val isGateway: Boolean = false,
    val isLocalDevice: Boolean = false,
    val isTrusted: Boolean = false,
    val isNewDevice: Boolean = false,
    val latencyMs: Long? = null,
    val openPorts: List<OpenPortInfo> = emptyList(),
    val services: List<AdvertisedService> = emptyList(),
    val portScanComplete: Boolean = false,
    val lastSeenMs: Long = System.currentTimeMillis()
) {
    val effectiveName: String get() = customLabel?.takeIf { it.isNotBlank() } ?: displayName
}

sealed interface AppScreen {
    data object Networks : AppScreen
    data object Analyzer : AppScreen
    data object Tools : AppScreen
    data class NetworkDetail(val networkId: String) : AppScreen
    data class DeviceDetail(val ip: String) : AppScreen
}
