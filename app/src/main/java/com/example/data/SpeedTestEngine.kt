package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.random.Random

enum class SpeedTestPhase(val label: String) {
    IDLE("Ready"),
    PING("Measuring Ping & Jitter…"),
    DOWNLOAD("Testing Download Speed…"),
    UPLOAD("Testing Upload Speed…"),
    DONE("Complete"),
    ERROR("Failed")
}

data class SpeedTestState(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val progress: Float = 0f,
    val currentMbps: Double = 0.0,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val pingMs: Long = 0L,
    val jitterMs: Long = 0L,
    val errorMessage: String? = null
)

class SpeedTestEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun runSpeedTest(
        onUpdate: (SpeedTestState) -> Unit
    ): SavedSpeedTest? = withContext(Dispatchers.IO) {
        try {
            // 1. Ping & Jitter (5 lightweight probes)
            var state = SpeedTestState(phase = SpeedTestPhase.PING, progress = 0.05f)
            onUpdate(state)

            val rtts = mutableListOf<Long>()
            repeat(5) { idx ->
                val t0 = System.nanoTime()
                val req = Request.Builder()
                    .url("https://speed.cloudflare.com/__down?bytes=0")
                    .header("Cache-Control", "no-cache")
                    .get()
                    .build()
                runCatching {
                    client.newCall(req).execute().use { resp ->
                        resp.body?.bytes()
                    }
                    val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
                    rtts.add(elapsedMs)
                }
                state = state.copy(progress = 0.05f + (idx + 1) * 0.03f)
                onUpdate(state)
            }

            if (rtts.isEmpty()) {
                onUpdate(
                    SpeedTestState(
                        phase = SpeedTestPhase.ERROR,
                        errorMessage = "Could not reach speed test server. Check internet connection."
                    )
                )
                return@withContext null
            }

            val pingMs = rtts.sorted()[rtts.size / 2]
            val jitterMs = if (rtts.size > 1) {
                rtts.zipWithNext { a, b -> abs(a - b) }.average().toLong()
            } else 0L

            // 2. Download Test (8 MB real payload)
            state = state.copy(
                phase = SpeedTestPhase.DOWNLOAD,
                progress = 0.22f,
                pingMs = pingMs,
                jitterMs = jitterMs,
                currentMbps = 0.0
            )
            onUpdate(state)

            val downloadBytesTarget = 8_000_000L
            val dlStartNs = System.nanoTime()
            var totalDownloaded = 0L
            val dlReq = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=$downloadBytesTarget")
                .header("Cache-Control", "no-cache")
                .get()
                .build()

            client.newCall(dlReq).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                val stream = resp.body?.byteStream() ?: error("Empty response stream")
                val buffer = ByteArray(16 * 1024)
                var lastEmit = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    totalDownloaded += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmit > 120) {
                        lastEmit = now
                        val elapsedSec = ((System.nanoTime() - dlStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                        val mbps = (totalDownloaded * 8.0) / elapsedSec / 1_000_000.0
                        val dlFrac = (totalDownloaded.toFloat() / downloadBytesTarget).coerceIn(0f, 1f)
                        state = state.copy(
                            progress = 0.22f + dlFrac * 0.43f,
                            currentMbps = mbps,
                            downloadMbps = mbps
                        )
                        onUpdate(state)
                    }
                }
            }
            val dlElapsedSec = ((System.nanoTime() - dlStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            val finalDownloadMbps = (totalDownloaded * 8.0) / dlElapsedSec / 1_000_000.0

            // 3. Upload Test (2 MB real payload)
            state = state.copy(
                phase = SpeedTestPhase.UPLOAD,
                progress = 0.68f,
                downloadMbps = finalDownloadMbps,
                currentMbps = 0.0
            )
            onUpdate(state)

            val uploadBytes = ByteArray(2_000_000).also { Random.nextBytes(it) }
            val ulStartNs = System.nanoTime()
            val ulReq = Request.Builder()
                .url("https://speed.cloudflare.com/__up")
                .post(uploadBytes.toRequestBody("application/octet-stream".toMediaType()))
                .build()

            client.newCall(ulReq).execute().use { resp ->
                if (!resp.isSuccessful) error("Upload failed (HTTP ${resp.code})")
            }
            val ulElapsedSec = ((System.nanoTime() - ulStartNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            val finalUploadMbps = (uploadBytes.size * 8.0) / ulElapsedSec / 1_000_000.0

            onUpdate(
                SpeedTestState(
                    phase = SpeedTestPhase.DONE,
                    progress = 1f,
                    currentMbps = finalDownloadMbps,
                    downloadMbps = finalDownloadMbps,
                    uploadMbps = finalUploadMbps,
                    pingMs = pingMs,
                    jitterMs = jitterMs
                )
            )

            SavedSpeedTest(
                downloadMbps = finalDownloadMbps,
                uploadMbps = finalUploadMbps,
                pingMs = pingMs,
                jitterMs = jitterMs,
                timestampMs = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            onUpdate(
                SpeedTestState(
                    phase = SpeedTestPhase.ERROR,
                    errorMessage = e.message ?: "Speed test interrupted."
                )
            )
            null
        }
    }
}
