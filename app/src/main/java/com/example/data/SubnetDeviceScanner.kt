package com.example.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.ConnectException
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class SubnetDeviceScanner(private val context: Context) {

    private val nsdManager =
        context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager

    private val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val discoveredServices = ConcurrentHashMap<String, MutableList<AdvertisedService>>()

    private val nsdServiceTypes = listOf(
        "_http._tcp.",
        "_ipp._tcp.",
        "_printer._tcp.",
        "_ssh._tcp.",
        "_smb._tcp.",
        "_airplay._tcp.",
        "_raop._tcp.",
        "_googlecast._tcp.",
        "_androidtvremote2._tcp.",
        "_companion-link._tcp.",
        "_homekit._tcp.",
        "_hap._tcp.",
        "_spotify-connect._tcp.",
        "_workstation._tcp.",
        "_device-info._tcp."
    )

    // Ports that reliably elicit either OPEN or TCP RST (ECONNREFUSED) from live hosts
    private val livenessProbePorts = listOf(80, 443, 62078, 135, 22)

    fun startMdnsDiscovery(onServiceFound: (AdvertisedService) -> Unit) {
        stopMdnsDiscovery()
        val manager = nsdManager ?: return

        nsdServiceTypes.forEach { serviceType ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit
                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                override fun onServiceLost(service: NsdServiceInfo) = Unit

                override fun onServiceFound(service: NsdServiceInfo) {
                    runCatching {
                        manager.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                val hostIp = resolved.host?.hostAddress ?: return
                                val attrs = resolved.attributes?.mapNotNull { (k, v) ->
                                    val value = v?.let { String(it, StandardCharsets.UTF_8) }.orEmpty()
                                    if (value.isNotBlank()) k to value else null
                                }?.toMap().orEmpty()

                                val adv = AdvertisedService(
                                    serviceName = resolved.serviceName.orEmpty(),
                                    serviceType = serviceType.trimEnd('.'),
                                    port = resolved.port,
                                    hostIp = hostIp,
                                    attributes = attrs
                                )
                                val list = discoveredServices.getOrPut(hostIp) { mutableListOf() }
                                synchronized(list) {
                                    if (list.none { it.serviceName == adv.serviceName && it.port == adv.port }) {
                                        list.add(adv)
                                    }
                                }
                                onServiceFound(adv)
                            }
                        })
                    }
                }
            }
            runCatching {
                manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                activeListeners.add(listener)
            }
        }
    }

    fun stopMdnsDiscovery() {
        val manager = nsdManager ?: return
        activeListeners.forEach { listener ->
            runCatching { manager.stopServiceDiscovery(listener) }
        }
        activeListeners.clear()
    }

    fun servicesForHost(ip: String): List<AdvertisedService> {
        return discoveredServices[ip]?.toList().orEmpty()
    }

    /**
     * Sends a multicast SSDP M-SEARCH to uncover smart TVs, routers, media cast devices,
     * speakers, cameras, and UPnP-enabled hosts that may drop standard TCP probes.
     */
    suspend fun runSsdpDiscovery(
        timeoutMs: Int = 2400,
        onDeviceFound: (NetworkDevice) -> Unit
    ) = withContext(Dispatchers.IO) {
        val seen = mutableSetOf<String>()
        val socket = runCatching { DatagramSocket() }.getOrNull() ?: return@withContext
        try {
            socket.soTimeout = 400
            val message = buildString {
                append("M-SEARCH * HTTP/1.1\r\n")
                append("HOST: 239.255.255.250:1900\r\n")
                append("MAN: \"ssdp:discover\"\r\n")
                append("MX: 2\r\n")
                append("ST: ssdp:all\r\n\r\n")
            }.toByteArray(StandardCharsets.UTF_8)

            val group = InetAddress.getByName("239.255.255.250")
            val packet = DatagramPacket(message, message.size, group, 1900)
            // Send twice for reliability over Wi-Fi
            runCatching { socket.send(packet) }
            runCatching { socket.send(packet) }

            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(2048)

            while (System.currentTimeMillis() < deadline) {
                try {
                    val response = DatagramPacket(buf, buf.size)
                    socket.receive(response)
                    val ip = response.address?.hostAddress ?: continue
                    if (!seen.add(ip)) continue

                    val body = String(response.data, 0, response.length, StandardCharsets.UTF_8)
                    val serverHeader = body.lineSequence()
                        .firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
                        ?.substringAfter(":")?.trim()
                    val stHeader = body.lineSequence()
                        .firstOrNull { it.startsWith("ST:", ignoreCase = true) }
                        ?.substringAfter(":")?.trim()
                    val locHeader = body.lineSequence()
                        .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                        ?.substringAfter(":")?.trim()

                    val svcLabel = stHeader?.substringAfterLast(":")?.takeIf { it.isNotBlank() } ?: "UPnP"
                    val adv = AdvertisedService(
                        serviceName = serverHeader?.take(36) ?: "UPnP Device",
                        serviceType = "ssdp:$svcLabel",
                        port = 1900,
                        hostIp = ip,
                        attributes = buildMap {
                            if (!locHeader.isNullOrBlank()) put("location", locHeader.take(64))
                            if (!serverHeader.isNullOrBlank()) put("server", serverHeader.take(64))
                        }
                    )
                    val list = discoveredServices.getOrPut(ip) { mutableListOf() }
                    synchronized(list) {
                        if (list.none { it.serviceType == adv.serviceType && it.port == adv.port }) {
                            list.add(adv)
                        }
                    }

                    val deviceType = inferDeviceType(
                        isGateway = false,
                        isLocal = false,
                        ports = emptyList(),
                        services = listOf(adv),
                        hostname = serverHeader
                    )
                    val xmlIdentity = DeviceNameResolver.fetchSsdpXmlIdentity(locHeader)
                    val combinedModel = listOfNotNull(xmlIdentity?.manufacturer, xmlIdentity?.modelName)
                        .distinct()
                        .joinToString(" ")
                        .takeIf { it.isNotBlank() }

                    val displayName = xmlIdentity?.friendlyName
                        ?: combinedModel
                        ?: serverHeader
                            ?.substringBefore("/")
                            ?.replace("_", " ")
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                        ?: "UPnP Host ${ip.substringAfterLast(".")}"

                    onDeviceFound(
                        NetworkDevice(
                            ip = ip,
                            displayName = displayName,
                            hostname = combinedModel ?: serverHeader,
                            macHint = "Protected by Android",
                            vendor = xmlIdentity?.manufacturer,
                            deviceType = deviceType,
                            isGateway = false,
                            isLocalDevice = false,
                            latencyMs = null,
                            openPorts = emptyList(),
                            services = listOf(adv)
                        )
                    )
                } catch (_: SocketTimeoutException) {
                    // Continue until deadline
                }
            }
        } finally {
            runCatching { socket.close() }
        }
    }

    /**
     * Reads /proc/net/arp when accessible on the device to catch hosts already known
     * by the Linux neighbor cache.
     */
    private fun readArpCache(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        runCatching {
            val file = File("/proc/net/arp")
            if (!file.exists() || !file.canRead()) return emptyMap()
            file.useLines { lines ->
                lines.drop(1).forEach { line ->
                    val cols = line.trim().split(Regex("\\s+"))
                    if (cols.size >= 4) {
                        val ip = cols[0]
                        val mac = cols[3]
                        if (ip.contains(".") && mac != "00:00:00:00:00:00" && mac.contains(":")) {
                            result[ip] = mac.uppercase()
                        }
                    }
                }
            }
        }
        return result
    }

    suspend fun scanSubnet(
        connection: ActiveConnectionInfo,
        onProgress: (scanned: Int, total: Int) -> Unit,
        onDeviceFound: (NetworkDevice) -> Unit
    ) = withContext(Dispatchers.IO) {
        if (connection.localIp == "—") return@withContext

        val hosts = WifiScanner.generateSubnetHosts(connection.localIp, connection.prefixLength)
        val total = hosts.size
        val counter = AtomicInteger(0)
        val gateway = connection.gatewayIp

        // Emit local Android device immediately
        onDeviceFound(buildLocalDevice(connection))

        // Read ARP neighbor table immediately for instant hits on compatible Android versions
        val arpCache = readArpCache()
        arpCache.forEach { (ip, mac) ->
            if (ip != connection.localIp) {
                onDeviceFound(
                    NetworkDevice(
                        ip = ip,
                        displayName = if (ip == gateway) "Wi-Fi Router / Gateway" else "Device ${ip.substringAfterLast(".")}",
                        hostname = null,
                        macHint = mac,
                        deviceType = if (ip == gateway) DeviceType.ROUTER else DeviceType.UNKNOWN,
                        isGateway = ip == gateway,
                        isLocalDevice = false,
                        latencyMs = null,
                        openPorts = emptyList(),
                        services = servicesForHost(ip)
                    )
                )
            }
        }

        val semaphore = Semaphore(64)

        coroutineScope {
            // Kick off SSDP multicast discovery in parallel with the subnet sweep
            val ssdpJob = async {
                runSsdpDiscovery(timeoutMs = 3000) { ssdpDevice ->
                    onDeviceFound(ssdpDevice)
                }
            }

            // Sweep all subnet IPs concurrently
            hosts.map { ip ->
                async {
                    semaphore.withPermit {
                        if (ip == connection.localIp) {
                            onProgress(counter.incrementAndGet(), total)
                            return@withPermit
                        }
                        val device = probeHostThorough(
                            ip = ip,
                            isGateway = (ip == gateway),
                            knownMac = when {
                                ip == gateway && connection.bssid != "Hidden" -> connection.bssid
                                arpCache.containsKey(ip) -> arpCache[ip]
                                else -> null
                            },
                            alreadyInArp = arpCache.containsKey(ip)
                        )
                        if (device != null) {
                            onDeviceFound(device)
                        }
                        onProgress(counter.incrementAndGet(), total)
                    }
                }
            }.awaitAll()

            ssdpJob.await()
        }
    }

    private fun buildLocalDevice(connection: ActiveConnectionInfo): NetworkDevice {
        val modelName = buildString {
            val manufacturer = Build.MANUFACTURER?.replaceFirstChar { it.uppercase() }.orEmpty()
            val model = Build.MODEL.orEmpty()
            if (model.startsWith(manufacturer, ignoreCase = true)) {
                append(model)
            } else {
                append(manufacturer)
                if (manufacturer.isNotBlank() && model.isNotBlank()) append(" ")
                append(model)
            }
        }.ifBlank { "This Android Device" }

        return NetworkDevice(
            ip = connection.localIp,
            displayName = modelName,
            hostname = runCatching { InetAddress.getByName(connection.localIp).canonicalHostName }.getOrNull(),
            macHint = "Randomized / Private MAC",
            deviceType = DeviceType.THIS_DEVICE,
            isGateway = false,
            isLocalDevice = true,
            latencyMs = 0L,
            openPorts = emptyList(),
            services = servicesForHost(connection.localIp)
        )
    }

    /**
     * Multi-signal host liveness probe:
     * 1. Checks TCP OPEN *or* TCP RST (ConnectException / ECONNREFUSED) — RST proves a host is alive!
     * 2. Falls back to real system ICMP ping (`/system/bin/ping -c 1 -W 1 <ip>`).
     * 3. Falls back to InetAddress.isReachable() and mDNS/ARP cache hits.
     * Once a host is confirmed alive, probes discovery ports to surface open services immediately.
     */
    private fun probeHostThorough(
        ip: String,
        isGateway: Boolean,
        knownMac: String?,
        alreadyInArp: Boolean
    ): NetworkDevice? {
        var alive = isGateway || alreadyInArp || servicesForHost(ip).isNotEmpty()
        var minLatency: Long? = null
        val openPorts = mutableListOf<OpenPortInfo>()
        val alreadyCheckedPorts = mutableSetOf<Int>()

        // Phase A: Fast TCP liveness check (OPEN *or* RST/ECONNREFUSED confirms host is alive!)
        for (port in livenessProbePorts) {
            alreadyCheckedPorts.add(port)
            val outcome = probeTcpLiveness(ip, port, timeoutMs = if (isGateway) 350 else 280)
            when (outcome) {
                is TcpProbeOutcome.Open -> {
                    alive = true
                    openPorts.add(outcome.portInfo)
                    if (minLatency == null || outcome.portInfo.latencyMs < minLatency) {
                        minLatency = outcome.portInfo.latencyMs
                    }
                    break
                }
                is TcpProbeOutcome.Refused -> {
                    // Host actively sent TCP RST — 100% online on the LAN even with closed ports!
                    alive = true
                    if (minLatency == null || outcome.latencyMs < minLatency) {
                        minLatency = outcome.latencyMs
                    }
                    break
                }
                TcpProbeOutcome.Timeout -> Unit
            }
        }

        // Phase B: Real ICMP ping fallback (catches sleeping phones, Windows hosts, IoT devices)
        if (!alive) {
            val pingLatency = icmpPing(ip)
            if (pingLatency != null) {
                alive = true
                minLatency = pingLatency
            }
        }

        // Phase C: InetAddress.isReachable final fallback
        if (!alive) {
            val t0 = System.currentTimeMillis()
            val ok = runCatching { InetAddress.getByName(ip).isReachable(300) }.getOrDefault(false)
            if (ok) {
                alive = true
                minLatency = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            }
        }

        val mdnsServices = servicesForHost(ip)
        if (!alive && mdnsServices.isEmpty()) return null

        // Host IS alive — now scan the remaining high-signal discovery ports for open services
        for (port in PortCatalog.discoveryPorts) {
            if (port in alreadyCheckedPorts) continue
            val open = testTcpPort(ip, port, timeoutMs = 240, grabBanner = false)
            if (open != null) {
                openPorts.add(open)
                if (minLatency == null || open.latencyMs < minLatency) {
                    minLatency = open.latencyMs
                }
            }
        }

        val reverseDns = runCatching {
            val addr = InetAddress.getByName(ip)
            addr.canonicalHostName.takeIf { !it.isNullOrBlank() && it != ip }
        }.getOrNull()

        // Try NetBIOS name query (Windows/Samba/NAS) if reverse DNS didn't return a name
        val netBiosName = if (reverseDns == null) DeviceNameResolver.queryNetBiosName(ip) else null

        // If device exposes a web port and still has no name, peek HTTP <title> / Server header
        val httpTitle = if (reverseDns == null && netBiosName == null) {
            val webPort = openPorts.firstOrNull { it.port in listOf(80, 8080, 81, 8000, 8008) }?.port
            webPort?.let { DeviceNameResolver.peekHttpTitle(ip, it) }
        } else null

        val bestHost = reverseDns ?: netBiosName ?: httpTitle
        val vendor = OuiVendorLookup.lookup(knownMac)

        val inferredType = inferDeviceType(
            isGateway = isGateway,
            isLocal = false,
            ports = openPorts.map { it.port },
            services = mdnsServices,
            hostname = bestHost
        )

        val displayName = resolveFriendlyName(
            ip = ip,
            isGateway = isGateway,
            hostname = bestHost,
            services = mdnsServices,
            deviceType = inferredType,
            vendor = vendor
        )

        return NetworkDevice(
            ip = ip,
            displayName = displayName,
            hostname = bestHost,
            macHint = knownMac ?: "Protected by Android",
            vendor = vendor,
            deviceType = inferredType,
            isGateway = isGateway,
            isLocalDevice = false,
            latencyMs = minLatency,
            openPorts = openPorts.sortedBy { it.port },
            services = mdnsServices
        )
    }

    private sealed interface TcpProbeOutcome {
        data class Open(val portInfo: OpenPortInfo) : TcpProbeOutcome
        data class Refused(val latencyMs: Long) : TcpProbeOutcome
        data object Timeout : TcpProbeOutcome
    }

    private fun probeTcpLiveness(ip: String, port: Int, timeoutMs: Int): TcpProbeOutcome {
        val socket = Socket()
        val start = System.currentTimeMillis()
        return try {
            socket.connect(InetSocketAddress(ip, port), timeoutMs)
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val entry = PortCatalog.lookup(port)
            TcpProbeOutcome.Open(
                OpenPortInfo(
                    port = entry.port,
                    protocol = entry.protocol,
                    serviceName = entry.serviceName,
                    category = entry.category,
                    description = entry.description,
                    risk = entry.risk,
                    advice = entry.advice,
                    latencyMs = latency
                )
            )
        } catch (e: ConnectException) {
            val msg = e.message?.lowercase().orEmpty()
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            // ECONNREFUSED means TCP RST received -> host is genuinely alive on the network!
            if (msg.contains("refused") || msg.contains("econnrefused")) {
                TcpProbeOutcome.Refused(latency)
            } else {
                TcpProbeOutcome.Timeout
            }
        } catch (_: Exception) {
            TcpProbeOutcome.Timeout
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun icmpPing(ip: String): Long? {
        return runCatching {
            val t0 = System.currentTimeMillis()
            val process = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "1", ip)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            val exitCode = process.waitFor()
            if (exitCode == 0) {
                // Try parsing exact RTT from ping output (e.g. time=12.4 ms)
                val match = Regex("time=([0-9.]+)\\s*ms").find(output)
                match?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.toLong()?.coerceAtLeast(1L)
                    ?: (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun scanDevicePorts(
        ip: String,
        ports: List<Int>,
        onProgress: (scanned: Int, total: Int) -> Unit,
        onPortFound: (OpenPortInfo) -> Unit
    ): List<OpenPortInfo> = withContext(Dispatchers.IO) {
        val total = ports.size
        val counter = AtomicInteger(0)
        val found = ConcurrentHashMap<Int, OpenPortInfo>()
        val semaphore = Semaphore(32)

        coroutineScope {
            ports.map { port ->
                async {
                    semaphore.withPermit {
                        val open = testTcpPort(ip, port, timeoutMs = 350, grabBanner = true)
                        if (open != null) {
                            found[port] = open
                            onPortFound(open)
                        }
                        onProgress(counter.incrementAndGet(), total)
                    }
                }
            }.awaitAll()
        }

        found.values.sortedBy { it.port }
    }

    suspend fun checkSinglePort(ip: String, port: Int): OpenPortInfo? = withContext(Dispatchers.IO) {
        testTcpPort(ip, port, timeoutMs = 750, grabBanner = true)
    }

    private fun testTcpPort(
        ip: String,
        port: Int,
        timeoutMs: Int,
        grabBanner: Boolean
    ): OpenPortInfo? {
        val socket = Socket()
        return try {
            val start = System.currentTimeMillis()
            socket.connect(InetSocketAddress(ip, port), timeoutMs)
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val banner = if (grabBanner) attemptBannerGrab(socket, port) else null
            val entry = PortCatalog.lookup(port)
            OpenPortInfo(
                port = entry.port,
                protocol = entry.protocol,
                serviceName = entry.serviceName,
                category = entry.category,
                description = entry.description,
                risk = entry.risk,
                advice = entry.advice,
                latencyMs = latency,
                banner = banner
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun attemptBannerGrab(socket: Socket, port: Int): String? {
        return runCatching {
            socket.soTimeout = 350
            when (port) {
                22, 21, 25, 110, 143 -> {
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    reader.readLine()?.trim()?.take(80)?.takeIf { it.isNotBlank() }
                }
                80, 81, 8000, 8080, 8081, 8090, 8123 -> {
                    val out = socket.getOutputStream()
                    out.write("HEAD / HTTP/1.0\r\nHost: localhost\r\n\r\n".toByteArray())
                    out.flush()
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    var line: String?
                    var serverHeader: String? = null
                    var lines = 0
                    while (reader.readLine().also { line = it } != null && lines < 12) {
                        val current = line ?: break
                        if (current.startsWith("Server:", ignoreCase = true)) {
                            serverHeader = current.substringAfter(":").trim().take(70)
                            break
                        }
                        if (current.isBlank()) break
                        lines++
                    }
                    serverHeader
                }
                else -> null
            }
        }.getOrNull()
    }

    companion object {
        fun inferDeviceType(
            isGateway: Boolean,
            isLocal: Boolean,
            ports: List<Int>,
            services: List<AdvertisedService>,
            hostname: String?
        ): DeviceType {
            if (isGateway) return DeviceType.ROUTER
            if (isLocal) return DeviceType.THIS_DEVICE

            val svcTypes = services.joinToString(" ") { "${it.serviceType} ${it.serviceName}".lowercase() }
            val host = hostname?.lowercase().orEmpty()

            return when {
                ports.contains(631) || ports.contains(9100) || ports.contains(515) ||
                    svcTypes.contains("ipp") || svcTypes.contains("printer") || host.contains("printer") -> DeviceType.PRINTER

                ports.contains(8008) || ports.contains(8009) || ports.contains(7000) ||
                    ports.contains(32400) || ports.contains(8096) ||
                    svcTypes.contains("googlecast") || svcTypes.contains("airplay") ||
                    svcTypes.contains("androidtv") || svcTypes.contains("spotify") ||
                    svcTypes.contains("dlna") || svcTypes.contains("mediarenderer") ||
                    host.contains("tv") || host.contains("chromecast") || host.contains("roku") -> DeviceType.MEDIA

                ports.contains(62078) || ports.contains(5555) ||
                    svcTypes.contains("companion-link") ||
                    host.contains("iphone") || host.contains("ipad") || host.contains("android") || host.contains("pixel") -> DeviceType.PHONE

                ports.contains(1883) || ports.contains(8883) || ports.contains(8123) ||
                    ports.contains(554) || svcTypes.contains("homekit") || svcTypes.contains("hap") ||
                    host.contains("cam") || host.contains("iot") || host.contains("esp") -> DeviceType.IOT

                ports.contains(3306) || ports.contains(5432) || ports.contains(6379) ||
                    ports.contains(27017) || ports.contains(9200) || ports.contains(2375) -> DeviceType.SERVER

                ports.contains(3389) || ports.contains(445) || ports.contains(548) ||
                    ports.contains(22) || ports.contains(5900) || svcTypes.contains("workstation") || svcTypes.contains("smb") -> DeviceType.COMPUTER

                else -> DeviceType.UNKNOWN
            }
        }

        fun resolveFriendlyName(
            ip: String,
            isGateway: Boolean,
            hostname: String?,
            services: List<AdvertisedService>,
            deviceType: DeviceType,
            vendor: String? = null
        ): String {
            val mdnsBest = DeviceNameResolver.extractMdnsBestName(services)
            if (isGateway) {
                return hostname?.substringBefore(".")
                    ?: mdnsBest
                    ?: vendor?.let { "$it Router" }
                    ?: "Wi-Fi Router / Gateway"
            }
            if (!mdnsBest.isNullOrBlank()) return mdnsBest
            if (!hostname.isNullOrBlank() && hostname != ip) {
                return hostname.substringBefore(".").replace("-", " ").replaceFirstChar { it.uppercase() }
            }
            if (!vendor.isNullOrBlank() && !vendor.startsWith("Private")) {
                return "$vendor ${if (deviceType == DeviceType.UNKNOWN) "Device" else deviceType.label}"
            }
            return when (deviceType) {
                DeviceType.PRINTER -> "Network Printer"
                DeviceType.MEDIA -> "Media / Cast Device"
                DeviceType.IOT -> "Smart / IoT Device"
                DeviceType.SERVER -> "Local Server"
                DeviceType.COMPUTER -> "Workstation / Host"
                DeviceType.PHONE -> "Mobile Device"
                else -> "Private Device .${ip.substringAfterLast(".")}"
            }
        }
    }
}
