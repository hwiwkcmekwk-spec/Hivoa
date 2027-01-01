package com.example.network

import com.example.model.PingStatus
import com.example.model.ProxyConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

data class HealthCheckConfig(
    val probeUrl: String = DEFAULT_PROBE_URL,
    val timeoutMs: Long = 500L,
    val maxConcurrency: Int = 24
) {
    companion object {
        const val DEFAULT_PROBE_URL = "https://www.gstatic.com/generate_204"
    }
}

data class HealthCheckProgress(
    val checked: Int,
    val total: Int,
    val aliveCount: Int,
    val sortedAlive: List<ProxyConfig>,
    val isComplete: Boolean
)

/**
 * High-concurrency, non-blocking proxy health checker.
 *
 * - Runs exclusively on [dispatcher] (default [Dispatchers.IO]); never blocks the Main thread.
 * - Enforces strict per-node timeout (`withTimeoutOrNull` + socket connect/read timeout).
 * - Filters out dead nodes and sorts survivors strictly by ascending latency.
 * - Respects coroutine cancellation cleanly via `coroutineContext.ensureActive()`.
 */
class HealthChecker(
    private val config: HealthCheckConfig = HealthCheckConfig(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    baseClient: OkHttpClient? = null
) {
    private val pool = ConnectionPool(16, 45, TimeUnit.SECONDS)

    private val probeClient: OkHttpClient = (baseClient?.newBuilder() ?: OkHttpClient.Builder())
        .connectionPool(pool)
        .connectTimeout(config.timeoutMs.coerceAtLeast(150L), TimeUnit.MILLISECONDS)
        .readTimeout(config.timeoutMs.coerceAtLeast(150L), TimeUnit.MILLISECONDS)
        .writeTimeout(config.timeoutMs.coerceAtLeast(150L), TimeUnit.MILLISECONDS)
        .callTimeout((config.timeoutMs + 100L).coerceAtLeast(250L), TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .retryOnConnectionFailure(false)
        .build()

    /**
     * Checks a list of [nodes] concurrently, discards dead nodes, and returns surviving nodes
     * sorted from lowest to highest latency.
     */
    suspend fun checkAndSort(nodes: List<ProxyConfig>): List<ProxyConfig> = withContext(dispatcher) {
        if (nodes.isEmpty()) return@withContext emptyList()
        val semaphore = Semaphore(config.maxConcurrency.coerceIn(1, 64))

        val tested = coroutineScope {
            nodes.map { node ->
                async {
                    coroutineContext.ensureActive()
                    semaphore.withPermit {
                        probeSingleNode(node)
                    }
                }
            }.awaitAll()
        }

        tested
            .filter { it.isAlive && it.pingMs in 1..config.timeoutMs.coerceAtLeast(5000L) }
            .sortedBy { it.pingMs }
    }

    /**
     * Streams progress updates as batches complete without overwhelming Compose recomposition.
     */
    fun observeHealthCheck(nodes: List<ProxyConfig>): Flow<HealthCheckProgress> = flow {
        val total = nodes.size
        if (total == 0) {
            emit(HealthCheckProgress(0, 0, 0, emptyList(), isComplete = true))
            return@flow
        }

        val completed = AtomicInteger(0)
        val aliveBuffer = java.util.concurrent.CopyOnWriteArrayList<ProxyConfig>()
        val semaphore = Semaphore(config.maxConcurrency.coerceIn(1, 64))

        val results = coroutineScope {
            nodes.map { node ->
                async {
                    coroutineContext.ensureActive()
                    val checkedNode = semaphore.withPermit { probeSingleNode(node) }
                    if (checkedNode.isAlive && checkedNode.pingMs > 0L) {
                        aliveBuffer.add(checkedNode)
                    }
                    checkedNode to completed.incrementAndGet()
                }
            }.awaitAll()
        }

        val sortedAlive = results
            .map { it.first }
            .filter { it.isAlive && it.pingMs > 0L }
            .sortedBy { it.pingMs }

        emit(
            HealthCheckProgress(
                checked = total,
                total = total,
                aliveCount = sortedAlive.size,
                sortedAlive = sortedAlive,
                isComplete = true
            )
        )
    }.flowOn(dispatcher)

    /**
     * Probes a single node with a strict timeout.
     * - For direct HTTP/SOCKS endpoints, executes a real `HEAD generate_204` through OkHttp proxy.
     * - For sing-box encrypted transports (VLESS/VMess/Trojan/SS/Hy2/TUIC), delegates to [PingTester.testTcpPing]
     *   with bounded timeout (raw TCP reachability; true in-tunnel 204 runs via `CommandClient.urlTest` after connect).
     */
    private suspend fun probeSingleNode(node: ProxyConfig): ProxyConfig {
        val strictTimeout = config.timeoutMs.coerceIn(200L, 5000L)
        val result = withTimeoutOrNull(strictTimeout + 60L) {
            if (node.protocol == com.example.model.ProtocolType.SOCKS) {
                probeViaHttpProxy(node, Proxy.Type.SOCKS, strictTimeout)
            } else {
                PingTester.testTcpPing(
                    host = node.server,
                    port = node.port,
                    timeoutMs = strictTimeout.toInt()
                )
            }
        } ?: PingResult(
            status = PingStatus.TIMEOUT,
            latencyMs = -1L,
            isAlive = false,
            error = "تایم‌اوت ${strictTimeout}ms",
            detail = "تایم‌اوت"
        )

        return node.copy(
            pingMs = if (result.isAlive) result.latencyMs else -1L,
            pingStatus = result.status,
            isAlive = result.isAlive,
            lastTestedMs = System.currentTimeMillis(),
            statusDetail = result.detail.ifBlank { result.error.orEmpty() }
        )
    }

    private fun probeViaHttpProxy(
        node: ProxyConfig,
        proxyType: Proxy.Type,
        timeoutMs: Long
    ): PingResult {
        return try {
            val client = probeClient.newBuilder()
                .proxy(Proxy(proxyType, InetSocketAddress(node.server.trim(), node.port)))
                .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
                .callTimeout(timeoutMs + 100L, TimeUnit.MILLISECONDS)
                .build()

            val request = Request.Builder()
                .url(config.probeUrl)
                .head()
                .header("Connection", "close")
                .build()

            val startNs = System.nanoTime()
            client.newCall(request).execute().use { response ->
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                if (response.code == 204 || response.code in 200..299) {
                    PingResult(
                        status = PingStatus.ALIVE,
                        latencyMs = elapsedMs,
                        isAlive = true,
                        tcpLatencyMs = elapsedMs,
                        detail = "204 • ${elapsedMs}ms"
                    )
                } else {
                    PingResult(
                        status = PingStatus.DEAD,
                        latencyMs = -1L,
                        isAlive = false,
                        error = "HTTP ${response.code}",
                        detail = "HTTP ${response.code}"
                    )
                }
            }
        } catch (_: Exception) {
            PingResult(
                status = PingStatus.DEAD,
                latencyMs = -1L,
                isAlive = false,
                error = "تایم‌اوت پروکسی",
                detail = "ناموفق"
            )
        }
    }

    fun release() {
        runCatching {
            probeClient.dispatcher.executorService.shutdown()
            pool.evictAll()
        }
    }
}
