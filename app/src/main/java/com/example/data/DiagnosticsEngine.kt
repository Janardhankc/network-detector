package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PingReply(
    val seq: Int,
    val targetIp: String,
    val rttMs: Double?,
    val success: Boolean,
    val rawLine: String
)

data class PingSummary(
    val host: String,
    val replies: List<PingReply>,
    val minMs: Double?,
    val avgMs: Double?,
    val maxMs: Double?,
    val lossPercent: Int
)

data class TracerouteHop(
    val ttl: Int,
    val hopIp: String?,
    val hostname: String?,
    val rttMs: Double?,
    val reachedTarget: Boolean
)

data class DnsLookupResult(
    val query: String,
    val addresses: List<String>,
    val reverseHostname: String?,
    val latencyMs: Long,
    val error: String? = null
)

object DiagnosticsEngine {

    suspend fun runPing(
        host: String,
        count: Int = 5,
        onReply: (PingReply) -> Unit = {}
    ): PingSummary = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        val replies = mutableListOf<PingReply>()
        val rtts = mutableListOf<Double>()

        for (seq in 1..count) {
            val reply = runCatching {
                val t0 = System.currentTimeMillis()
                val process = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "2", cleanHost)
                    .redirectErrorStream(true)
                    .start()
                val out = process.inputStream.bufferedReader().readText()
                val exit = process.waitFor()
                val line = out.lineSequence()
                    .firstOrNull { it.contains("bytes from", ignoreCase = true) }
                    ?: out.lineSequence().firstOrNull { it.isNotBlank() }
                    ?: "No response"
                if (exit == 0) {
                    val rtt = Regex("time=([0-9.]+)\\s*ms").find(out)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
                        ?: (System.currentTimeMillis() - t0).toDouble().coerceAtLeast(1.0)
                    val ip = Regex("from\\s+([0-9a-fA-F.:]+)").find(line)?.groupValues?.getOrNull(1) ?: cleanHost
                    PingReply(seq, ip, rtt, true, line.trim())
                } else {
                    PingReply(seq, cleanHost, null, false, "Request timed out")
                }
            }.getOrElse {
                PingReply(seq, cleanHost, null, false, it.message ?: "Ping failed")
            }
            replies.add(reply)
            if (reply.rttMs != null) rtts.add(reply.rttMs)
            onReply(reply)
        }

        val loss = (((count - rtts.size).toDouble() / count.coerceAtLeast(1)) * 100).toInt()
        PingSummary(
            host = cleanHost,
            replies = replies,
            minMs = rtts.minOrNull(),
            avgMs = if (rtts.isNotEmpty()) rtts.average() else null,
            maxMs = rtts.maxOrNull(),
            lossPercent = loss
        )
    }

    suspend fun runTraceroute(
        host: String,
        maxHops: Int = 16,
        onHop: (TracerouteHop) -> Unit = {}
    ): List<TracerouteHop> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        val targetIp = runCatching { InetAddress.getByName(cleanHost).hostAddress }.getOrNull()
        val hops = mutableListOf<TracerouteHop>()

        for (ttl in 1..maxHops) {
            val hop = runCatching {
                val t0 = System.currentTimeMillis()
                val process = ProcessBuilder("/system/bin/ping", "-c", "1", "-t", ttl.toString(), "-W", "1", cleanHost)
                    .redirectErrorStream(true)
                    .start()
                val out = process.inputStream.bufferedReader().readText()
                val exit = process.waitFor()
                val elapsed = (System.currentTimeMillis() - t0).toDouble().coerceAtLeast(1.0)

                val fromMatch = Regex("From\\s+([0-9.]+)|from\\s+([0-9.]+)").find(out)
                val hopIp = fromMatch?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }
                val rtt = Regex("time=([0-9.]+)\\s*ms").find(out)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
                    ?: if (hopIp != null) elapsed else null
                val reached = (exit == 0) || (hopIp != null && targetIp != null && hopIp == targetIp)
                val hostname = hopIp?.let { ip ->
                    runCatching {
                        InetAddress.getByName(ip).canonicalHostName.takeIf { it != ip }
                    }.getOrNull()
                }
                TracerouteHop(ttl, hopIp, hostname, rtt, reached)
            }.getOrElse {
                TracerouteHop(ttl, null, null, null, false)
            }
            hops.add(hop)
            onHop(hop)
            if (hop.reachedTarget) break
        }
        hops
    }

    suspend fun runDnsLookup(query: String): DnsLookupResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        val t0 = System.currentTimeMillis()
        runCatching {
            val addrs = InetAddress.getAllByName(clean)
            val ips = addrs.mapNotNull { it.hostAddress }.distinct()
            val ptr = addrs.firstOrNull()?.canonicalHostName?.takeIf { it != clean }
            DnsLookupResult(
                query = clean,
                addresses = ips,
                reverseHostname = ptr,
                latencyMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            )
        }.getOrElse { err ->
            DnsLookupResult(
                query = clean,
                addresses = emptyList(),
                reverseHostname = null,
                latencyMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L),
                error = err.message ?: "Host not found"
            )
        }
    }

    /**
     * Broadcasts a standard 102-byte Wake-on-LAN magic packet over UDP ports 9 and 7.
     */
    suspend fun sendWakeOnLan(
        macAddress: String,
        broadcastIp: String = "255.255.255.255"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val hexParts = macAddress.uppercase().trim().split(Regex("[:\\-.\\s]+"))
            require(hexParts.size == 6 && hexParts.all { it.length == 2 }) {
                "Invalid MAC address. Use format AA:BB:CC:DD:EE:FF"
            }
            val macBytes = ByteArray(6) { i -> hexParts[i].toInt(16).toByte() }
            val packetBytes = ByteArray(6 + 16 * 6)
            for (i in 0 until 6) packetBytes[i] = 0xFF.toByte()
            for (i in 0 until 16) {
                System.arraycopy(macBytes, 0, packetBytes, 6 + i * 6, 6)
            }

            val targets = listOf(broadcastIp, "255.255.255.255").distinct()
            DatagramSocket().use { socket ->
                socket.broadcast = true
                for (ip in targets) {
                    val addr = InetAddress.getByName(ip)
                    for (port in listOf(9, 7)) {
                        val dp = DatagramPacket(packetBytes, packetBytes.size, addr, port)
                        socket.send(dp)
                    }
                }
            }
            "Magic packet sent to ${macAddress.uppercase()} ($broadcastIp)"
        }
    }

    fun computeBroadcastAddress(connection: ActiveConnectionInfo?): String {
        if (connection == null || connection.localIp == "—") return "255.255.255.255"
        val parts = connection.localIp.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return "255.255.255.255"
        val ipInt = (parts[0] shl 24) or (parts[1] shl 16) or (parts[2] shl 8) or parts[3]
        val mask = if (connection.prefixLength == 0) 0 else -1 shl (32 - connection.prefixLength)
        val bcast = ipInt or mask.inv()
        return listOf(
            (bcast ushr 24) and 0xFF,
            (bcast ushr 16) and 0xFF,
            (bcast ushr 8) and 0xFF,
            bcast and 0xFF
        ).joinToString(".")
    }

    fun buildTextReport(
        active: ActiveConnectionInfo?,
        networks: List<WifiNetworkInfo>,
        devices: List<NetworkDevice>,
        lastSpeed: SavedSpeedTest?
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return buildString {
            appendLine("=== Network Detector Report ===")
            appendLine("Generated: $dateStr")
            if (active != null) {
                appendLine()
                appendLine("--- Active Connection ---")
                appendLine("SSID: ${active.ssid}")
                appendLine("Local IP: ${active.localIp} (${active.subnetCidr})")
                appendLine("Gateway: ${active.gatewayIp ?: "Unknown"}")
                appendLine("DNS: ${active.dnsServers.joinToString(", ").ifEmpty { "Unknown" }}")
                appendLine("Band: ${active.bandLabel} | Channel: ${active.channel} | Link: ${active.linkSpeedMbps ?: "—"} Mbps")
            }
            if (lastSpeed != null) {
                appendLine()
                appendLine("--- Last Speed Test ---")
                appendLine("Download: ${"%.1f".format(lastSpeed.downloadMbps)} Mbps | Upload: ${"%.1f".format(lastSpeed.uploadMbps)} Mbps")
                appendLine("Ping: ${lastSpeed.pingMs} ms | Jitter: ${lastSpeed.jitterMs} ms")
            }
            appendLine()
            appendLine("--- Discovered Devices (${devices.size}) ---")
            devices.forEach { d ->
                val name = d.customLabel ?: d.displayName
                val newFlag = if (d.isNewDevice) " [NEW]" else ""
                val trustFlag = if (d.isTrusted) " [TRUSTED]" else ""
                appendLine("• $name (${d.ip})$newFlag$trustFlag — ${d.deviceType.label}")
                if (!d.vendor.isNullOrBlank()) appendLine("  Vendor: ${d.vendor}")
                if (!d.macHint.isNullOrBlank()) appendLine("  MAC/BSSID: ${d.macHint}")
                if (d.openPorts.isNotEmpty()) {
                    appendLine("  Open Ports: ${d.openPorts.joinToString(", ") { "${it.port}/${it.serviceName} [${it.risk.label}]" }}")
                }
                if (d.services.isNotEmpty()) {
                    appendLine("  Services: ${d.services.joinToString(", ") { "${it.serviceName}:${it.port}" }}")
                }
            }
            appendLine()
            appendLine("--- Nearby Wi-Fi Networks (${networks.size}) ---")
            networks.forEach { n ->
                val conn = if (n.isConnected) " [CONNECTED]" else ""
                appendLine("• ${n.ssid}$conn | ${n.bandLabel} CH ${n.channel} | ${n.rssiDbm} dBm | ${n.security}")
            }
        }
    }

    fun buildCsvReport(devices: List<NetworkDevice>): String {
        return buildString {
            appendLine("Name,CustomLabel,IP,Type,Vendor,MAC,LatencyMs,Trusted,New,OpenPorts,Services")
            devices.forEach { d ->
                val ports = d.openPorts.joinToString(";") { "${it.port}/${it.serviceName}" }
                val svcs = d.services.joinToString(";") { "${it.serviceName}:${it.port}" }
                appendLine(
                    listOf(
                        csvEscape(d.displayName),
                        csvEscape(d.customLabel.orEmpty()),
                        csvEscape(d.ip),
                        csvEscape(d.deviceType.label),
                        csvEscape(d.vendor.orEmpty()),
                        csvEscape(d.macHint.orEmpty()),
                        d.latencyMs?.toString().orEmpty(),
                        d.isTrusted.toString(),
                        d.isNewDevice.toString(),
                        csvEscape(ports),
                        csvEscape(svcs)
                    ).joinToString(",")
                )
            }
        }
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }
}
