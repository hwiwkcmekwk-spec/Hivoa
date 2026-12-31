package com.example.network

import com.example.vpn.CoreLogBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

data class CleanIpResult(
    val ip: String,
    val rttMs: Long,
    val rangeLabel: String
)

/**
 * Real concurrent Cloudflare Anycast clean-IP scanner.
 * Opens real TCP port-443 sockets to curated official Cloudflare edge prefixes,
 * measures genuine RTT latency, and sorts the fastest reachable edge IPs.
 */
object CloudflareCleanIpScanner {

    private val OFFICIAL_RANGES = listOf(
        "104.16" to "CF-104.16",
        "104.17" to "CF-104.17",
        "104.18" to "CF-104.18",
        "104.19" to "CF-104.19",
        "104.21" to "CF-104.21",
        "104.24" to "CF-104.24",
        "172.67" to "CF-172.67",
        "162.159" to "CF-162.159",
        "188.114" to "CF-188.114",
        "198.41" to "CF-198.41"
    )

    private fun generateCandidates(targetCount: Int): List<Pair<String, String>> {
        val out = LinkedHashMap<String, String>()
        // Include popular known edges first
        val seeds = listOf(
            "104.16.132.229" to "CF-104.16",
            "104.17.147.22" to "CF-104.17",
            "104.18.2.161" to "CF-104.18",
            "104.21.48.84" to "CF-104.21",
            "172.67.177.218" to "CF-172.67",
            "162.159.135.42" to "CF-162.159",
            "188.114.96.3" to "CF-188.114",
            "188.114.97.3" to "CF-188.114"
        )
        seeds.forEach { (ip, label) -> out[ip] = label }

        val rng = Random(System.currentTimeMillis())
        var guard = 0
        while (out.size < targetCount && guard < targetCount * 4) {
            guard++
            val (prefix, label) = OFFICIAL_RANGES[rng.nextInt(OFFICIAL_RANGES.size)]
            val o3 = if (prefix == "188.114") rng.nextInt(96, 100) else rng.nextInt(1, 254)
            val o4 = rng.nextInt(2, 253)
            out.putIfAbsent("$prefix.$o3.$o4", label)
        }
        return out.entries.map { it.key to it.value }
    }

    suspend fun scan(
        sampleCount: Int = 36,
        timeoutMs: Int = 950,
        concurrency: Int = 10,
        onProgress: (checked: Int, total: Int, latestFound: CleanIpResult?) -> Unit = { _, _, _ -> }
    ): List<CleanIpResult> = withContext(Dispatchers.IO) {
        val candidates = generateCandidates(sampleCount.coerceIn(12, 80))
        val total = candidates.size
        val checkedCounter = AtomicInteger(0)
        val semaphore = Semaphore(concurrency.coerceIn(4, 16))

        CoreLogBuffer.info("CF-SCAN", "Scanning $total Cloudflare edge IPs on TCP/443")

        val results = coroutineScope {
            candidates.map { (ip, label) ->
                async {
                    semaphore.withPermit {
                        val rtt = probeTcp443(ip, timeoutMs)
                        val found = if (rtt > 0L) CleanIpResult(ip = ip, rttMs = rtt, rangeLabel = label) else null
                        val checked = checkedCounter.incrementAndGet()
                        onProgress(checked, total, found)
                        found
                    }
                }
            }.awaitAll().filterNotNull().sortedBy { it.rttMs }
        }

        if (results.isNotEmpty()) {
            CoreLogBuffer.ok("CF-SCAN", "Found ${results.size} clean IPs · Best ${results.first().ip} (${results.first().rttMs}ms)")
        } else {
            CoreLogBuffer.warn("CF-SCAN", "No reachable Cloudflare IPs responded within ${timeoutMs}ms")
        }
        results
    }

    private fun probeTcp443(ip: String, timeoutMs: Int): Long {
        val socket = Socket()
        return try {
            val startNs = System.nanoTime()
            socket.connect(InetSocketAddress(ip, 443), timeoutMs)
            ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        } catch (_: Throwable) {
            -1L
        } finally {
            runCatching { socket.close() }
        }
    }

    /**
     * Replaces the server address inside a proxy rawUri (leaving SNI/Host intact so CDN routing works!).
     */
    fun applyCleanIpToUri(rawUri: String, oldServer: String, cleanIp: String): String {
        val trimmed = rawUri.trim()
        if (trimmed.isBlank() || oldServer.isBlank() || cleanIp.isBlank()) return trimmed
        if (trimmed.startsWith("vmess://", ignoreCase = true)) {
            return try {
                val b64 = trimmed.substringAfter("vmess://").substringBefore("#").trim()
                val decoded = com.example.parser.ConfigParser.decodeSafeBase64(b64) ?: return trimmed
                val json = org.json.JSONObject(decoded)
                if (json.optString("host").isBlank()) {
                    json.put("host", oldServer)
                }
                if (json.optString("sni").isBlank()) {
                    json.put("sni", oldServer)
                }
                json.put("add", cleanIp)
                val reEncoded = android.util.Base64.encodeToString(
                    json.toString().toByteArray(Charsets.UTF_8),
                    android.util.Base64.NO_WRAP
                )
                "vmess://$reEncoded"
            } catch (_: Throwable) {
                trimmed
            }
        }
        // Standard URI: replace only @oldServer: with @cleanIp:
        val target = "@$oldServer:"
        return if (trimmed.contains(target)) {
            trimmed.replaceFirst(target, "@$cleanIp:")
        } else {
            trimmed
        }
    }
}
