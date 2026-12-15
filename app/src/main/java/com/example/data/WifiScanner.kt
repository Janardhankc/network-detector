package com.example.data

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlin.math.abs

class WifiScanner(private val context: Context) {

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun isWifiEnabled(): Boolean = runCatching { wifiManager.isWifiEnabled }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun triggerScan(): Boolean {
        return runCatching {
            @Suppress("DEPRECATION")
            wifiManager.startScan()
        }.getOrDefault(false)
    }

    fun observeScanComplete(): Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                    trySend(Unit)
                }
            }
        }
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    @SuppressLint("MissingPermission")
    fun readActiveConnection(): ActiveConnectionInfo {
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val linkProperties = activeNetwork?.let { connectivityManager.getLinkProperties(it) }

        val isWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isEthernet = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

        val wifiInfo: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (capabilities?.transportInfo as? WifiInfo) ?: runCatching {
                @Suppress("DEPRECATION")
                wifiManager.connectionInfo
            }.getOrNull()
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                wifiManager.connectionInfo
            }.getOrNull()
        }

        val rawSsid = wifiInfo?.ssid?.removePrefix("\"")?.removeSuffix("\"")
        val cleanSsid = when {
            isEthernet && rawSsid.isNullOrBlank() -> "Ethernet LAN"
            rawSsid.isNullOrBlank() || rawSsid == "<unknown ssid>" -> if (isWifi) "Connected Wi-Fi" else "Not Connected"
            else -> rawSsid
        }

        val bssid = wifiInfo?.bssid?.takeIf { it != "02:00:00:00:00:00" } ?: "Hidden"
        val frequency = wifiInfo?.frequency?.takeIf { it > 0 }
        val rssi = wifiInfo?.rssi?.takeIf { it > -127 && it < 0 }
        val linkSpeed = wifiInfo?.linkSpeed?.takeIf { it > 0 }

        val (localIp, prefixLen) = extractIpv4AndPrefix(linkProperties)
        val gatewayIp = extractGatewayIp(linkProperties, localIp)
        val dnsServers = linkProperties?.dnsServers
            ?.filterIsInstance<Inet4Address>()
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            ?: emptyList()

        val subnetMask = prefixToMask(prefixLen)
        val networkAddr = computeNetworkAddress(localIp, prefixLen)
        val cidr = if (localIp != "—") "$networkAddr/$prefixLen" else "—"

        return ActiveConnectionInfo(
            ssid = cleanSsid,
            bssid = bssid,
            localIp = localIp,
            subnetMask = subnetMask,
            prefixLength = prefixLen,
            subnetCidr = cidr,
            gatewayIp = gatewayIp,
            dnsServers = dnsServers,
            linkSpeedMbps = linkSpeed,
            frequencyMhz = frequency,
            bandLabel = frequency?.let(::frequencyToBand) ?: if (isEthernet) "Ethernet" else "—",
            channel = frequency?.let(::frequencyToChannel) ?: 0,
            rssiDbm = rssi,
            isWifiConnected = isWifi,
            isEthernetConnected = isEthernet
        )
    }

    @SuppressLint("MissingPermission")
    fun readNearbyNetworks(active: ActiveConnectionInfo): List<WifiNetworkInfo> {
        val scanResults: List<ScanResult> = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())

        // Group by SSID (falling back to BSSID for hidden SSIDs), keeping strongest AP per SSID
        val mapped = scanResults
            .groupBy { result ->
                val name = readSsid(result)
                if (name.isBlank()) "HIDDEN_${result.BSSID}" else name
            }
            .map { (key, aps) ->
                val best = aps.maxByOrNull { it.level }!!
                val displaySsid = if (key.startsWith("HIDDEN_")) "Hidden Network" else key
                val security = parseSecurity(best.capabilities)
                val isOpen = security == "Open"
                val isConn = active.isWifiConnected && (
                    (active.bssid != "Hidden" && aps.any { it.BSSID.equals(active.bssid, ignoreCase = true) }) ||
                        (displaySsid == active.ssid && displaySsid != "Hidden Network" && displaySsid != "Connected Wi-Fi")
                    )

                WifiNetworkInfo(
                    id = best.BSSID ?: key,
                    ssid = displaySsid,
                    bssid = best.BSSID ?: "Unknown",
                    frequencyMhz = best.frequency,
                    bandLabel = frequencyToBand(best.frequency),
                    channel = frequencyToChannel(best.frequency),
                    rssiDbm = best.level,
                    signalQualityPercent = rssiToPercent(best.level),
                    security = security,
                    isOpen = isOpen,
                    isConnected = isConn,
                    linkSpeedMbps = if (isConn) active.linkSpeedMbps else null,
                    capabilitiesRaw = best.capabilities ?: ""
                )
            }
            .toMutableList()

        // Ensure active connected network always appears at the top even if scan results are empty/throttled
        if (active.hasActiveLan && mapped.none { it.isConnected }) {
            val activeRssi = active.rssiDbm ?: -45
            val activeFreq = active.frequencyMhz ?: 2412
            mapped.add(
                0,
                WifiNetworkInfo(
                    id = "active_${active.bssid}_${active.ssid}",
                    ssid = active.ssid,
                    bssid = active.bssid,
                    frequencyMhz = activeFreq,
                    bandLabel = active.bandLabel,
                    channel = active.channel,
                    rssiDbm = activeRssi,
                    signalQualityPercent = if (active.isEthernetConnected) 100 else rssiToPercent(activeRssi),
                    security = if (active.isEthernetConnected) "Wired LAN" else "Connected",
                    isOpen = false,
                    isConnected = true,
                    linkSpeedMbps = active.linkSpeedMbps,
                    capabilitiesRaw = ""
                )
            )
        }

        return mapped.sortedWith(
            compareByDescending<WifiNetworkInfo> { it.isConnected }
                .thenByDescending { it.rssiDbm }
        )
    }

    private fun readSsid(result: ScanResult): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result.wifiSsid?.toString()?.removePrefix("\"")?.removeSuffix("\"")?.trim().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            result.SSID?.trim().orEmpty()
        }
    }

    private fun extractIpv4AndPrefix(linkProperties: LinkProperties?): Pair<String, Int> {
        val lpAddress = linkProperties?.linkAddresses?.firstOrNull {
            it.address is Inet4Address && !it.address.isLoopbackAddress
        }
        if (lpAddress != null) {
            val ip = lpAddress.address.hostAddress ?: "—"
            val prefix = lpAddress.prefixLength.coerceIn(1, 32)
            return ip to prefix
        }

        // Fallback via NetworkInterface enumeration
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val intf = interfaces.nextElement()
                if (!intf.isUp || intf.isLoopback) continue
                for (ifAddr in intf.interfaceAddresses) {
                    val addr = ifAddr.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        val prefix = ifAddr.networkPrefixLength.toInt().coerceIn(8, 30)
                        return ip to prefix
                    }
                }
            }
        }
        return "—" to 24
    }

    private fun extractGatewayIp(linkProperties: LinkProperties?, localIp: String): String? {
        val defaultRoute = linkProperties?.routes?.firstOrNull { route ->
            route.isDefaultRoute && route.gateway is Inet4Address &&
                route.gateway?.hostAddress != "0.0.0.0"
        }
        if (defaultRoute?.gateway?.hostAddress != null) {
            return defaultRoute.gateway?.hostAddress
        }
        // Heuristic fallback for /24 if Android hides default route
        val parts = localIp.split(".")
        return if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}.1" else null
    }

    companion object {
        fun frequencyToBand(freqMhz: Int): String = when {
            freqMhz in 2400..2500 -> "2.4 GHz"
            freqMhz in 4900..5924 -> "5 GHz"
            freqMhz in 5925..7125 -> "6 GHz"
            else -> "Wi-Fi"
        }

        fun frequencyToChannel(freqMhz: Int): Int = when {
            freqMhz == 2484 -> 14
            freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
            freqMhz in 5000..5900 -> (freqMhz - 5000) / 5
            freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
            else -> 0
        }

        fun rssiToPercent(rssi: Int): Int {
            return when {
                rssi >= -50 -> 100
                rssi <= -100 -> 0
                else -> (2 * (rssi + 100)).coerceIn(0, 100)
            }
        }

        fun parseSecurity(capabilities: String?): String {
            val caps = capabilities?.uppercase().orEmpty()
            return when {
                caps.contains("WPA3") || caps.contains("SAE") -> "WPA3"
                caps.contains("WPA2") && caps.contains("WPA-") -> "WPA2/WPA"
                caps.contains("WPA2") || caps.contains("RSN") -> "WPA2"
                caps.contains("WPA") -> "WPA"
                caps.contains("WEP") -> "WEP"
                caps.contains("EAP") -> "Enterprise"
                else -> "Open"
            }
        }

        fun prefixToMask(prefixLength: Int): String {
            val mask = if (prefixLength == 0) 0 else -1 shl (32 - prefixLength)
            return listOf(
                (mask ushr 24) and 0xFF,
                (mask ushr 16) and 0xFF,
                (mask ushr 8) and 0xFF,
                mask and 0xFF
            ).joinToString(".")
        }

        fun computeNetworkAddress(ip: String, prefixLength: Int): String {
            val parts = ip.split(".").mapNotNull { it.toIntOrNull() }
            if (parts.size != 4) return ip
            val ipInt = (parts[0] shl 24) or (parts[1] shl 16) or (parts[2] shl 8) or parts[3]
            val mask = if (prefixLength == 0) 0 else -1 shl (32 - prefixLength)
            val net = ipInt and mask
            return listOf(
                (net ushr 24) and 0xFF,
                (net ushr 16) and 0xFF,
                (net ushr 8) and 0xFF,
                net and 0xFF
            ).joinToString(".")
        }

        fun generateSubnetHosts(localIp: String, prefixLength: Int, maxHosts: Int = 254): List<String> {
            val parts = localIp.split(".").mapNotNull { it.toIntOrNull() }
            if (parts.size != 4) return emptyList()
            // Cap scanning scope to a /24 window around the local host to keep scans responsive
            val effectivePrefix = prefixLength.coerceIn(24, 30)
            val ipInt = (parts[0] shl 24) or (parts[1] shl 16) or (parts[2] shl 8) or parts[3]
            val mask = -1 shl (32 - effectivePrefix)
            val networkInt = ipInt and mask
            val totalAddresses = (1 shl (32 - effectivePrefix)) - 2
            val count = totalAddresses.coerceIn(1, maxHosts)

            return (1..count).map { offset ->
                val addr = networkInt + offset
                "${(addr ushr 24) and 0xFF}.${(addr ushr 16) and 0xFF}.${(addr ushr 8) and 0xFF}.${addr and 0xFF}"
            }.sortedBy { host ->
                val lastOctet = host.substringAfterLast(".").toIntOrNull() ?: 999
                // Prioritize common router/server octets first for fast UI feedback
                when (lastOctet) {
                    1 -> 0
                    254 -> 1
                    else -> abs(lastOctet - parts[3]) + 2
                }
            }
        }
    }
}
