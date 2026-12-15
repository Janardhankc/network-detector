package com.example.data

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets

data class ResolvedDeviceIdentity(
    val friendlyName: String? = null,
    val manufacturer: String? = null,
    val modelName: String? = null
)

object DeviceNameResolver {

    /**
     * Fetches a UPnP/SSDP device description XML from its LOCATION header and extracts
     * <friendlyName>, <manufacturer>, and <modelName>.
     */
    fun fetchSsdpXmlIdentity(locationUrl: String?): ResolvedDeviceIdentity? {
        if (locationUrl.isNullOrBlank()) return null
        if (!locationUrl.startsWith("http://", ignoreCase = true) &&
            !locationUrl.startsWith("https://", ignoreCase = true)
        ) return null

        return runCatching {
            val conn = (URL(locationUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 900
                readTimeout = 1000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val xml = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { reader ->
                    val buf = CharArray(8192)
                    val read = reader.read(buf)
                    if (read > 0) String(buf, 0, read) else ""
                }
                val friendly = extractXmlTag(xml, "friendlyName")
                val mfg = extractXmlTag(xml, "manufacturer")
                val model = extractXmlTag(xml, "modelName")
                if (friendly == null && mfg == null && model == null) null
                else ResolvedDeviceIdentity(friendly, mfg, model)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /**
     * Sends a standard NetBIOS Node Status (NBSTAT) UDP query to port 137 to uncover
     * Windows, macOS Samba, Linux, and NAS computer names.
     */
    fun queryNetBiosName(ip: String, timeoutMs: Int = 320): String? {
        return runCatching {
            val packetData = byteArrayOf(
                0x80.toByte(), 0x94.toByte(), // Transaction ID
                0x00, 0x00, // Flags
                0x00, 0x01, // Questions: 1
                0x00, 0x00, // Answer RRs
                0x00, 0x00, // Authority RRs
                0x00, 0x00, // Additional RRs
                0x20,       // Name length (32 bytes encoded '*')
                0x43, 0x4B, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                0x00,       // Null terminator
                0x00, 0x21, // Type: NBSTAT
                0x00, 0x01  // Class: IN
            )

            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMs
                val addr = InetAddress.getByName(ip)
                socket.send(DatagramPacket(packetData, packetData.size, addr, 137))
                val respBuf = ByteArray(1024)
                val respPacket = DatagramPacket(respBuf, respBuf.size)
                socket.receive(respPacket)
                val len = respPacket.length
                if (len < 57) return@use null
                val numNames = respBuf[56].toInt() and 0xFF
                val baseOffset = 57
                for (i in 0 until numNames) {
                    val off = baseOffset + i * 18
                    if (off + 18 > len) break
                    val rawName = String(respBuf, off, 15, StandardCharsets.US_ASCII).trim()
                    val suffix = respBuf[off + 15].toInt() and 0xFF
                    // 0x00 workstation name or 0x20 file server name
                    if ((suffix == 0x00 || suffix == 0x20) && rawName.isNotBlank() && !rawName.startsWith("__")) {
                        return@use rawName
                    }
                }
                null
            }
        }.getOrNull()
    }

    /**
     * Reads the first 4 KB of an HTTP page on an open web port to grab its <title> or Server header.
     * Great for routers, IP cameras, NAS dashboards, and printers.
     */
    fun peekHttpTitle(ip: String, port: Int, timeoutMs: Int = 550): String? {
        return runCatching {
            val socket = Socket()
            try {
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                socket.soTimeout = timeoutMs
                val out = socket.getOutputStream()
                out.write("GET / HTTP/1.0\r\nHost: $ip\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                out.flush()
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                val sb = StringBuilder()
                val buf = CharArray(1024)
                var total = 0
                while (total < 4096) {
                    val n = reader.read(buf)
                    if (n <= 0) break
                    sb.append(buf, 0, n)
                    total += n
                }
                val text = sb.toString()
                val title = Regex("<title[^>]*>([^<]{2,64})</title>", RegexOption.IGNORE_CASE)
                    .find(text)?.groupValues?.getOrNull(1)
                    ?.replace(Regex("\\s+"), " ")
                    ?.trim()
                if (!title.isNullOrBlank() &&
                    !title.equals("Index of /", ignoreCase = true) &&
                    !title.contains("404", ignoreCase = true) &&
                    !title.contains("301", ignoreCase = true) &&
                    !title.contains("302", ignoreCase = true)
                ) {
                    return@runCatching title
                }
                Regex("^Server:\\s*(.{2,48})$", setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
                    .find(text)?.groupValues?.getOrNull(1)?.trim()
            } finally {
                runCatching { socket.close() }
            }
        }.getOrNull()
    }

    /**
     * Extracts exact friendly/model names from mDNS TXT attributes (Chromecast, AirPlay, IPP printers).
     */
    fun extractMdnsBestName(services: List<AdvertisedService>): String? {
        for (svc in services) {
            val attrs = svc.attributes
            val fn = attrs["fn"]?.trim()?.takeIf { it.isNotBlank() }
            val md = attrs["md"]?.trim()?.takeIf { it.isNotBlank() }
            val ty = attrs["ty"]?.trim()?.takeIf { it.isNotBlank() }
            val model = attrs["model"]?.trim()?.takeIf { it.isNotBlank() }

            if (fn != null && md != null && !fn.contains(md, ignoreCase = true)) {
                return "$fn ($md)"
            }
            if (fn != null) return fn
            if (ty != null) return ty
            if (model != null) {
                val clean = if (svc.serviceName.isNotBlank()) "${svc.serviceName} ($model)" else model
                return clean
            }
        }
        return services.firstOrNull { it.serviceName.isNotBlank() }?.serviceName
    }

    private fun extractXmlTag(xml: String, tag: String): String? {
        val match = Regex("<$tag[^>]*>([^<]{1,80})</$tag>", RegexOption.IGNORE_CASE).find(xml)
        return match?.groupValues?.getOrNull(1)
            ?.replace("&amp;", "&")
            ?.replace("&quot;", "\"")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
    }
}
