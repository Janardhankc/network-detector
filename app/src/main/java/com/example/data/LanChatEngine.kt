package com.example.data

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.UUID

enum class LanMessageType(val wire: String) {
    CHAT("CHAT"),
    ALERT("ALERT");

    companion object {
        fun fromWire(value: String): LanMessageType =
            if (value.equals("ALERT", ignoreCase = true)) ALERT else CHAT
    }
}

data class LanChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val senderName: String,
    val senderIp: String,
    val targetIp: String, // "BROADCAST" or specific IPv4
    val type: LanMessageType,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isOutgoing: Boolean = false
)

/**
 * Serverless LAN peer-to-peer chat & instant alert engine using UDP broadcast/unicast.
 * Any device on the same Wi-Fi running Network Detector receives messages instantly.
 */
class LanChatEngine {

    private var listenSocket: DatagramSocket? = null

    fun localDeviceLabel(): String {
        val mfg = Build.MANUFACTURER?.replaceFirstChar { it.uppercase() }.orEmpty()
        val model = Build.MODEL.orEmpty()
        return if (model.startsWith(mfg, ignoreCase = true)) model else "$mfg $model".trim()
            .ifBlank { "Android Device" }
    }

    suspend fun startListening(
        localIpProvider: () -> String,
        onMessageReceived: (LanChatMessage) -> Unit
    ) = withContext(Dispatchers.IO) {
        stopListening()
        val socket = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                bind(InetSocketAddress(LAN_PORT))
            }
        }.getOrNull() ?: return@withContext

        listenSocket = socket
        val buf = ByteArray(4096)

        try {
            while (isActive && !socket.isClosed) {
                val packet = DatagramPacket(buf, buf.size)
                runCatching {
                    socket.receive(packet)
                    val remoteIp = packet.address?.hostAddress ?: return@runCatching
                    val myIp = localIpProvider()
                    if (remoteIp == myIp) return@runCatching // Ignore own broadcast echo

                    val raw = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                    val json = JSONObject(raw)
                    val msg = LanChatMessage(
                        id = json.optString("id", UUID.randomUUID().toString()),
                        senderName = json.optString("sender", "Peer ${remoteIp.substringAfterLast(".")}"),
                        senderIp = remoteIp,
                        targetIp = json.optString("target", "BROADCAST"),
                        type = LanMessageType.fromWire(json.optString("type", "CHAT")),
                        text = json.optString("text", ""),
                        timestampMs = json.optLong("ts", System.currentTimeMillis()),
                        isOutgoing = false
                    )
                    if (msg.text.isNotBlank()) {
                        onMessageReceived(msg)
                    }
                }
            }
        } finally {
            stopListening()
        }
    }

    suspend fun sendMessage(
        text: String,
        type: LanMessageType,
        targetIp: String, // "BROADCAST" or specific IPv4
        broadcastIp: String,
        localIp: String
    ): Result<LanChatMessage> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanText = text.trim()
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }

            val sender = localDeviceLabel()
            val id = UUID.randomUUID().toString()
            val ts = System.currentTimeMillis()
            val payload = JSONObject().apply {
                put("id", id)
                put("sender", sender)
                put("type", type.wire)
                put("target", targetIp)
                put("text", cleanText)
                put("ts", ts)
            }.toString().toByteArray(StandardCharsets.UTF_8)

            val destAddresses = if (targetIp == "BROADCAST" || targetIp.isBlank()) {
                listOf(broadcastIp, "255.255.255.255").distinct()
            } else {
                listOf(targetIp)
            }

            DatagramSocket().use { socket ->
                socket.broadcast = true
                for (ip in destAddresses) {
                    val addr = InetAddress.getByName(ip)
                    socket.send(DatagramPacket(payload, payload.size, addr, LAN_PORT))
                }
            }

            LanChatMessage(
                id = id,
                senderName = sender,
                senderIp = localIp,
                targetIp = targetIp.ifBlank { "BROADCAST" },
                type = type,
                text = cleanText,
                timestampMs = ts,
                isOutgoing = true
            )
        }
    }

    fun stopListening() {
        runCatching { listenSocket?.close() }
        listenSocket = null
    }

    companion object {
        const val LAN_PORT = 45678
    }
}
