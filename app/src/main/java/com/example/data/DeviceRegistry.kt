package com.example.data

import android.content.Context

data class SavedSpeedTest(
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Long,
    val jitterMs: Long,
    val timestampMs: Long
)

class DeviceRegistry(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "network_detector_registry",
        Context.MODE_PRIVATE
    )

    fun getLabel(ip: String, mac: String?): String? {
        val macKey = validMacKey(mac)
        if (macKey != null) {
            prefs.getString("label_mac_$macKey", null)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return prefs.getString("label_ip_$ip", null)?.takeIf { it.isNotBlank() }
    }

    fun setLabel(ip: String, mac: String?, label: String) {
        val clean = label.trim()
        val editor = prefs.edit()
        val macKey = validMacKey(mac)
        if (clean.isEmpty()) {
            editor.remove("label_ip_$ip")
            if (macKey != null) editor.remove("label_mac_$macKey")
        } else {
            editor.putString("label_ip_$ip", clean)
            if (macKey != null) editor.putString("label_mac_$macKey", clean)
        }
        editor.apply()
    }

    fun isTrusted(ip: String, mac: String?): Boolean {
        val macKey = validMacKey(mac)
        if (macKey != null && prefs.contains("trusted_mac_$macKey")) {
            return prefs.getBoolean("trusted_mac_$macKey", false)
        }
        return prefs.getBoolean("trusted_ip_$ip", false)
    }

    fun setTrusted(ip: String, mac: String?, trusted: Boolean) {
        val editor = prefs.edit()
        editor.putBoolean("trusted_ip_$ip", trusted)
        val macKey = validMacKey(mac)
        if (macKey != null) editor.putBoolean("trusted_mac_$macKey", trusted)
        editor.apply()
    }

    fun wasSeenBefore(ip: String, mac: String?): Boolean {
        val seenSet = prefs.getStringSet("seen_hosts", emptySet()) ?: emptySet()
        val key = validMacKey(mac) ?: ip
        return seenSet.contains(key) || seenSet.contains(ip)
    }

    fun markSeen(ip: String, mac: String?) {
        val current = (prefs.getStringSet("seen_hosts", emptySet()) ?: emptySet()).toMutableSet()
        current.add(ip)
        validMacKey(mac)?.let { current.add(it) }
        prefs.edit().putStringSet("seen_hosts", current).apply()
    }

    fun saveLastSpeedTest(result: SavedSpeedTest) {
        prefs.edit()
            .putFloat("speed_dl", result.downloadMbps.toFloat())
            .putFloat("speed_ul", result.uploadMbps.toFloat())
            .putLong("speed_ping", result.pingMs)
            .putLong("speed_jitter", result.jitterMs)
            .putLong("speed_ts", result.timestampMs)
            .apply()
    }

    fun loadLastSpeedTest(): SavedSpeedTest? {
        val ts = prefs.getLong("speed_ts", 0L)
        if (ts == 0L) return null
        return SavedSpeedTest(
            downloadMbps = prefs.getFloat("speed_dl", 0f).toDouble(),
            uploadMbps = prefs.getFloat("speed_ul", 0f).toDouble(),
            pingMs = prefs.getLong("speed_ping", 0L),
            jitterMs = prefs.getLong("speed_jitter", 0L),
            timestampMs = ts
        )
    }

    private fun validMacKey(mac: String?): String? {
        if (mac.isNullOrBlank()) return null
        val cleaned = mac.uppercase().trim()
        return if (cleaned.matches(Regex("^([0-9A-F]{2}[:-]){5}[0-9A-F]{2}$"))) {
            cleaned.replace("-", ":")
        } else {
            null
        }
    }
}
