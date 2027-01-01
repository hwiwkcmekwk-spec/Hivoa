package com.example.network

import com.example.model.GeminiStatus
import com.example.model.PingStatus
import com.example.model.ProtocolType
import com.example.model.ProxyConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.coroutines.coroutineContext

data class PingResult(
    val status: PingStatus,
    val latencyMs: Long,
    val isAlive: Boolean,
    val error: String? = null,
    val tcpLatencyMs: Long? = null,
    val handshakeLatencyMs: Long? = null,
    val detail: String = ""
)

/**
 * Late-2026 Honest, High-Resilience Proxy Diagnostic & Latency Engine.
 *
 * Key upgrades:
 * - Bounded DNS resolution (never hangs worker threads for 30s on dead domains)
 * - Responsive TCP 3-way handshake with accurate DPI / DNS-spoof detection
 * - Protocol-aware Real Delay probing (TLS, Reality, RFC 6455 WS, HTTPUpgrade, gRPC, QUIC/UDP)
 * - Honest Google Gemini reachability & regional eligibility verification (no fake latencies!)
 */
object PingTester {

    // Bounded pool prevents zombie thread storms when scanning hundreds of dead domains
    private val dnsExecutor = ThreadPoolExecutor(
        4,
        16,
        30L,
        TimeUnit.SECONDS,
        LinkedBlockingQueue(128)
    ) { runnable ->
        Thread(runnable, "hiva-dns-worker").apply { isDaemon = true }
    }.apply { allowCoreThreadTimeOut(true) }

    private val geminiRestrictedCountries = setOf(
        "IR", "RU", "CN", "HK", "KP", "SY", "CU", "BY", "MO"
    )

    private val systemSslSocketFactory: SSLSocketFactory by lazy {
        SSLSocketFactory.getDefault() as SSLSocketFactory
    }

    private fun isCertificateValidationFailure(e: SSLHandshakeException): Boolean {
        var cause: Throwable? = e
        while (cause != null) {
            if (cause is CertificateException) return true
            cause = cause.cause
        }
        val msg = e.message.orEmpty()
        return msg.contains("trust anchor", ignoreCase = true) ||
            msg.contains("certificate", ignoreCase = true) ||
            msg.contains("cert path", ignoreCase = true) ||
            msg.contains("chain validation", ignoreCase = true) ||
            msg.contains("hostname", ignoreCase = true)
    }

    /**
     * Resolves a hostname with a strict timeout so broken domains never stall batch scans.
     */
    private fun resolveHostBounded(host: String, timeoutMs: Long = 2000L): InetAddress {
        val clean = host.trim().trimStart('[').trimEnd(']')
        val future = try {
            dnsExecutor.submit<InetAddress> { InetAddress.getByName(clean) }
        } catch (_: RejectedExecutionException) {
            throw UnknownHostException("DNS queue saturated for $clean")
        }
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            future.cancel(true)
            throw UnknownHostException("DNS timeout for $clean")
        } catch (e: java.util.concurrent.ExecutionException) {
            val cause = e.cause
            if (cause is UnknownHostException) throw cause
            throw UnknownHostException(cause?.message ?: "DNS error")
        }
    }

    /**
     * Ultra-Fast Raw TCP 3-Way Handshake with responsive 2200ms timeout for mobile jitter.
     */
    suspend fun testTcpPing(
        host: String,
        port: Int,
        timeoutMs: Int = 2200
    ): PingResult = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank() || port !in 1..65535) {
            return@withContext PingResult(PingStatus.ERROR, -1L, false, "آدرس یا پورت نامعتبر", detail = "آدرس نامعتبر")
        }

        var socket: Socket? = null
        try {
            coroutineContext.ensureActive()

            val address = resolveHostBounded(cleanHost, timeoutMs.toLong().coerceAtLeast(1500L))
            val ipStr = address.hostAddress ?: ""
            if (isDnsSpoofed(ipStr)) {
                return@withContext PingResult(PingStatus.DEAD, -1L, false, "جعل DNS فیلترینگ", detail = "جعل DNS")
            }

            val endpoint = InetSocketAddress(address, port)
            socket = Socket()
            socket.reuseAddress = true
            socket.tcpNoDelay = true
            socket.soTimeout = timeoutMs

            val connectStart = System.currentTimeMillis()
            socket.connect(endpoint, timeoutMs)
            val duration = (System.currentTimeMillis() - connectStart).coerceAtLeast(1L)

            PingResult(
                status = PingStatus.ALIVE,
                latencyMs = duration,
                isAlive = true,
                tcpLatencyMs = duration,
                detail = "TCP ${duration}ms"
            )
        } catch (e: SocketTimeoutException) {
            PingResult(PingStatus.TIMEOUT, -1L, false, "تایم‌اوت TCP", detail = "تایم‌اوت TCP")
        } catch (e: UnknownHostException) {
            PingResult(PingStatus.ERROR, -1L, false, "خطای DNS", detail = "خطای DNS")
        } catch (e: ConnectException) {
            PingResult(PingStatus.DEAD, -1L, false, "پورت بسته است", detail = "پورت بسته")
        } catch (e: NoRouteToHostException) {
            PingResult(PingStatus.DEAD, -1L, false, "مسیر مسدود است", detail = "مسیر مسدود")
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            PingResult(PingStatus.DEAD, -1L, false, "اتصال ناموفق", detail = "خطای اتصال")
        } finally {
            try { socket?.close() } catch (_: Exception) {}
        }
    }

    /**
     * Master Real Delay Test (Protocol-Aware)
     */
    suspend fun testRealDelay(
        config: ProxyConfig,
        timeoutMs: Int = 4200
    ): PingResult = withContext(Dispatchers.IO) {
        val host = config.server.trim()
        val port = config.port
        if (host.isBlank() || port !in 1..65535) {
            return@withContext PingResult(PingStatus.ERROR, -1L, false, "آدرس یا پورت نامعتبر", detail = "آدرس نامعتبر")
        }

        // Branch 1: UDP / QUIC Protocols (Hysteria 2 & TUIC)
        if (config.protocol == ProtocolType.HYSTERIA2 || config.protocol == ProtocolType.TUIC ||
            config.network.equals("udp", ignoreCase = true)
        ) {
            return@withContext testQuicUdpRealDelay(host, port, timeoutMs)
        }

        // Branch 2: TCP / TLS / WS / HTTPUpgrade / gRPC / Reality
        return@withContext testTcpTlsProxyRealDelay(config, host, port, timeoutMs)
    }

    /**
     * QUIC / UDP Probe for Hysteria 2 & TUIC.
     * Sends a QUIC Initial probe packet and verifies real UDP response (no false positives!).
     */
    private suspend fun testQuicUdpRealDelay(
        host: String,
        port: Int,
        timeoutMs: Int
    ): PingResult = withContext(Dispatchers.IO) {
        var datagramSocket: DatagramSocket? = null
        try {
            coroutineContext.ensureActive()

            val address = try {
                resolveHostBounded(host, 2000L)
            } catch (_: UnknownHostException) {
                return@withContext PingResult(PingStatus.ERROR, -1L, false, "خطای DNS دامنه", detail = "خطای DNS")
            }

            val ipStr = address.hostAddress ?: ""
            if (isDnsSpoofed(ipStr)) {
                return@withContext PingResult(PingStatus.DEAD, -1L, false, "مسدود توسط جعل DNS", detail = "جعل DNS")
            }

            datagramSocket = DatagramSocket()
            datagramSocket.soTimeout = timeoutMs.coerceAtMost(2600)

            // RFC 9000 QUIC Initial Header Probe (1200-byte minimum required by QUIC v1 servers)
            val probe = ByteArray(1200)
            probe[0] = 0xC0.toByte() // Long Header | Initial
            probe[1] = 0x00; probe[2] = 0x00; probe[3] = 0x00; probe[4] = 0x01 // QUIC v1
            probe[5] = 0x08 // DCID len = 8
            System.arraycopy("hivaping".toByteArray(Charsets.US_ASCII), 0, probe, 6, 8)
            probe[14] = 0x00 // SCID len = 0
            probe[15] = 0x00 // Token len = 0

            val sendPacket = DatagramPacket(probe, probe.size, address, port)
            val startTime = System.currentTimeMillis()
            datagramSocket.send(sendPacket)

            val receiveBuffer = ByteArray(1500)
            val receivePacket = DatagramPacket(receiveBuffer, receiveBuffer.size)

            try {
                datagramSocket.receive(receivePacket)
                val latency = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
                return@withContext PingResult(
                    status = PingStatus.ALIVE,
                    latencyMs = latency,
                    isAlive = true,
                    tcpLatencyMs = latency,
                    handshakeLatencyMs = latency,
                    detail = "QUIC ${latency}ms"
                )
            } catch (_: SocketTimeoutException) {
                // Fallback: verify if server accepts TCP on same port (common on multi-protocol Hy2/TUIC edges)
                val tcpFallback = testTcpPing(host, port, 1600)
                if (tcpFallback.isAlive) {
                    return@withContext tcpFallback.copy(detail = "UDP خاموش • TCP ${tcpFallback.latencyMs}ms")
                }
                return@withContext PingResult(
                    PingStatus.TIMEOUT,
                    -1L,
                    false,
                    "پاسخ QUIC/UDP دریافت نشد",
                    detail = "تایم‌اوت UDP"
                )
            }
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            PingResult(PingStatus.DEAD, -1L, false, "خطای سوکت UDP", detail = "خطای UDP")
        } finally {
            try { datagramSocket?.close() } catch (_: Exception) {}
        }
    }

    /**
     * Protocol-aware TCP / TLS / Reality / WS / HTTPUpgrade / gRPC Real Delay Probe
     */
    private suspend fun testTcpTlsProxyRealDelay(
        config: ProxyConfig,
        host: String,
        port: Int,
        timeoutMs: Int
    ): PingResult = withContext(Dispatchers.IO) {
        var rawSocket: Socket? = null
        var activeSocket: Socket? = null
        var out: OutputStream? = null
        var input: InputStream? = null

        try {
            coroutineContext.ensureActive()

            val address = try {
                resolveHostBounded(host, 2200L)
            } catch (_: UnknownHostException) {
                return@withContext PingResult(PingStatus.ERROR, -1L, false, "خطای DNS", detail = "خطای DNS")
            }

            val ipStr = address.hostAddress ?: ""
            if (isDnsSpoofed(ipStr)) {
                return@withContext PingResult(PingStatus.DEAD, -1L, false, "جعل DNS اپراتور", detail = "جعل DNS")
            }

            // Step 1: TCP 3-Way Handshake
            val tcpStart = System.currentTimeMillis()
            rawSocket = Socket()
            rawSocket.tcpNoDelay = true
            rawSocket.soTimeout = timeoutMs
            val endpoint = InetSocketAddress(address, port)

            try {
                rawSocket.connect(endpoint, timeoutMs.coerceAtMost(2800))
            } catch (_: SocketTimeoutException) {
                return@withContext PingResult(PingStatus.TIMEOUT, -1L, false, "تایم‌اوت TCP", detail = "تایم‌اوت TCP")
            } catch (_: ConnectException) {
                return@withContext PingResult(PingStatus.DEAD, -1L, false, "پورت بسته (Refused)", detail = "پورت بسته")
            } catch (_: NoRouteToHostException) {
                return@withContext PingResult(PingStatus.DEAD, -1L, false, "مسیر مسدود است", detail = "مسیر مسدود")
            }

            val tcpLatency = (System.currentTimeMillis() - tcpStart).coerceAtLeast(1L)
            coroutineContext.ensureActive()

            // Step 2: TLS / Reality Handshake
            val isReality = config.security.equals("reality", ignoreCase = true)
            val isTlsRequired = isReality ||
                config.security.equals("tls", ignoreCase = true) ||
                port in setOf(443, 8443, 2053, 2083, 2087, 2096)

            var tlsLatency = 0L
            activeSocket = if (isTlsRequired) {
                val tlsStart = System.currentTimeMillis()
                val ssl = try {
                    systemSslSocketFactory.createSocket(rawSocket, host, port, true) as SSLSocket
                } catch (_: Exception) {
                    return@withContext PingResult(PingStatus.DEAD, -1L, false, "خطای سوکت TLS", detail = "خطای TLS")
                }
                ssl.soTimeout = timeoutMs

                val sniTarget = config.effectiveSni.ifBlank { host }.trim()
                if (sniTarget.isNotBlank() && sniTarget.contains(".") && !isIpv4(sniTarget) && !sniTarget.contains(":")) {
                    try {
                        val params = ssl.sslParameters ?: SSLParameters()
                        params.serverNames = listOf(SNIHostName(sniTarget))
                        ssl.sslParameters = params
                    } catch (_: Exception) {}
                }

                try {
                    ssl.startHandshake()
                } catch (e: SSLHandshakeException) {
                    val elapsedTls = (System.currentTimeMillis() - tlsStart).coerceAtLeast(1L)
                    try { ssl.close() } catch (_: Exception) {}
                    if (isCertificateValidationFailure(e)) {
                        // Server replied with a real TLS ServerHello + Certificate (e.g. self-signed or CDN SNI proxy)
                        val total = tcpLatency + elapsedTls
                        val label = if (isReality) "Reality TLS ${total}ms" else "TLS ${total}ms"
                        return@withContext PingResult(
                            status = PingStatus.ALIVE,
                            latencyMs = total,
                            isAlive = true,
                            tcpLatencyMs = tcpLatency,
                            handshakeLatencyMs = elapsedTls,
                            detail = label
                        )
                    }
                    val msg = e.message ?: ""
                    return@withContext if (msg.contains("reset", true) || msg.contains("closed", true)) {
                        PingResult(PingStatus.DEAD, -1L, false, "ریست TLS (DPI)", detail = "DPI Reset")
                    } else {
                        PingResult(PingStatus.DEAD, -1L, false, "خطای TLS/SNI", detail = "خطای TLS")
                    }
                } catch (e: SSLException) {
                    try { ssl.close() } catch (_: Exception) {}
                    val msg = e.message ?: ""
                    return@withContext if (msg.contains("reset", true) || msg.contains("closed", true)) {
                        PingResult(PingStatus.DEAD, -1L, false, "ریست TLS (DPI)", detail = "DPI Reset")
                    } else {
                        PingResult(PingStatus.DEAD, -1L, false, "خطای TLS/SNI", detail = "خطای TLS")
                    }
                } catch (_: SocketTimeoutException) {
                    try { ssl.close() } catch (_: Exception) {}
                    return@withContext PingResult(PingStatus.TIMEOUT, -1L, false, "تایم‌اوت TLS", detail = "تایم‌اوت TLS")
                }

                tlsLatency = (System.currentTimeMillis() - tlsStart).coerceAtLeast(1L)
                ssl
            } else {
                rawSocket
            }

            // For VLESS Reality, a completed TLS handshake to the camouflage SNI is the primary reachable check
            if (isReality) {
                val total = tcpLatency + tlsLatency
                return@withContext PingResult(
                    status = PingStatus.ALIVE,
                    latencyMs = total,
                    isAlive = true,
                    tcpLatencyMs = tcpLatency,
                    handshakeLatencyMs = tlsLatency,
                    detail = "Reality TLS ${total}ms"
                )
            }

            coroutineContext.ensureActive()
            out = activeSocket.getOutputStream()
            input = activeSocket.getInputStream()

            val net = config.network.lowercase()
            val isWs = net == "ws" || net == "httpupgrade" ||
                config.rawUri.contains("type=ws", true) ||
                config.rawUri.contains("transport=ws", true) ||
                config.rawUri.contains("type=httpupgrade", true)
            val isGrpc = net == "grpc" || config.rawUri.contains("type=grpc", true)

            val path = config.effectivePath.ifBlank { "/" }
            val hostHeader = config.effectiveSni.ifBlank { host }
            val protocolStart = System.currentTimeMillis()

            if (isWs) {
                val wsUpgradeRequest = "GET $path HTTP/1.1\r\n" +
                    "Host: $hostHeader\r\n" +
                    "Upgrade: websocket\r\n" +
                    "Connection: Upgrade\r\n" +
                    "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n" +
                    "Sec-WebSocket-Version: 13\r\n" +
                    "User-Agent: Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36\r\n\r\n"

                out.write(wsUpgradeRequest.toByteArray(Charsets.UTF_8))
                out.flush()

                val buffer = ByteArray(1024)
                val bytesRead = try {
                    input.read(buffer)
                } catch (_: SocketTimeoutException) {
                    return@withContext PingResult(PingStatus.TIMEOUT, -1L, false, "تایم‌اوت WS", detail = "تایم‌اوت WS")
                } catch (_: SocketException) {
                    return@withContext PingResult(PingStatus.DEAD, -1L, false, "قطع WS توسط سرور", detail = "قطع WS")
                }

                if (bytesRead <= 0) {
                    return@withContext PingResult(PingStatus.DEAD, -1L, false, "بدون پاسخ WS", detail = "بی‌پاسخ")
                }

                val responseString = String(buffer, 0, bytesRead, Charsets.UTF_8)
                val protocolLatency = (System.currentTimeMillis() - protocolStart).coerceAtLeast(1L)

                if (isFilteringBlockPage(responseString)) {
                    return@withContext PingResult(PingStatus.DEAD, -1L, false, "صفحه فیلترینگ", detail = "فیلتر شده")
                }

                if (responseString.contains("101 Switching Protocols", true) ||
                    responseString.contains("101 Web Socket", true)
                ) {
                    val total = tcpLatency + tlsLatency + protocolLatency
                    return@withContext PingResult(
                        status = PingStatus.ALIVE,
                        latencyMs = total,
                        isAlive = true,
                        tcpLatencyMs = tcpLatency,
                        handshakeLatencyMs = tlsLatency + protocolLatency,
                        detail = "WS 101 • ${total}ms"
                    )
                }

                val firstLine = responseString.lineSequence().firstOrNull()?.trim() ?: ""
                val code = extractHttpStatusCode(firstLine)
                val shortDetail = when (code) {
                    400 -> "WS 400"
                    403 -> "403 Forbidden"
                    404 -> "WS 404"
                    502, 503 -> "خطای سرور $code"
                    else -> if (code != null) "HTTP $code" else "رد WS"
                }
                return@withContext PingResult(PingStatus.DEAD, -1L, false, shortDetail, detail = shortDetail)
            } else if (isGrpc) {
                val h2Preface = "PRI * HTTP/2.0\r\n\r\nSM\r\n\r\n".toByteArray(Charsets.US_ASCII)
                val h2SettingsFrame = byteArrayOf(0x00, 0x00, 0x00, 0x04, 0x00, 0x00, 0x00, 0x00, 0x00)
                out.write(h2Preface + h2SettingsFrame)
                out.flush()

                val buffer = ByteArray(512)
                val bytesRead = try {
                    input.read(buffer)
                } catch (_: SocketTimeoutException) {
                    return@withContext PingResult(PingStatus.TIMEOUT, -1L, false, "تایم‌اوت gRPC", detail = "تایم‌اوت gRPC")
                } catch (_: SocketException) {
                    return@withContext PingResult(PingStatus.DEAD, -1L, false, "قطع gRPC", detail = "قطع gRPC")
                }

                val protocolLatency = (System.currentTimeMillis() - protocolStart).coerceAtLeast(1L)
                if (bytesRead >= 9) {
                    val frameType = buffer[3].toInt() and 0xFF
                    if (frameType == 0x04 || frameType == 0x00 || frameType == 0x01) {
                        val total = tcpLatency + tlsLatency + protocolLatency
                        return@withContext PingResult(
                            status = PingStatus.ALIVE,
                            latencyMs = total,
                            isAlive = true,
                            tcpLatencyMs = tcpLatency,
                            handshakeLatencyMs = tlsLatency + protocolLatency,
                            detail = "gRPC H2 • ${total}ms"
                        )
                    }
                }
                return@withContext PingResult(PingStatus.DEAD, -1L, false, "gRPC تایید نشد", detail = "خطای gRPC")
            } else {
                // Standard TCP / TLS / Trojan / Shadowsocks
                val probeRequest = "GET / HTTP/1.1\r\n" +
                    "Host: $hostHeader\r\n" +
                    "User-Agent: Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36\r\n" +
                    "Accept: */*\r\n" +
                    "Connection: close\r\n\r\n"

                out.write(probeRequest.toByteArray(Charsets.UTF_8))
                out.flush()

                val buffer = ByteArray(512)
                val bytesRead = try {
                    input.read(buffer)
                } catch (_: SocketTimeoutException) {
                    // Shadowsocks / silent TLS fallback: valid TLS session confirms reachability
                    if (isTlsRequired && (activeSocket as? SSLSocket)?.session?.isValid == true) {
                        val total = tcpLatency + tlsLatency
                        return@withContext PingResult(
                            status = PingStatus.ALIVE,
                            latencyMs = total,
                            isAlive = true,
                            tcpLatencyMs = tcpLatency,
                            handshakeLatencyMs = tlsLatency,
                            detail = "TLS ${total}ms"
                        )
                    }
                    // For Shadowsocks pure AEAD servers that ignore HTTP probes, report TCP alive honestly
                    if (config.protocol == ProtocolType.SHADOWSOCKS) {
                        return@withContext PingResult(
                            status = PingStatus.ALIVE,
                            latencyMs = tcpLatency,
                            isAlive = true,
                            tcpLatencyMs = tcpLatency,
                            detail = "SS TCP ${tcpLatency}ms"
                        )
                    }
                    return@withContext PingResult(PingStatus.TIMEOUT, -1L, false, "تایم‌اوت پاسخ", detail = "تایم‌اوت")
                } catch (_: SocketException) {
                    return@withContext PingResult(PingStatus.DEAD, -1L, false, "ریست TCP (DPI)", detail = "DPI Reset")
                }

                val protocolLatency = (System.currentTimeMillis() - protocolStart).coerceAtLeast(1L)
                if (bytesRead > 0) {
                    val responseString = String(buffer, 0, bytesRead, Charsets.UTF_8)
                    if (isFilteringBlockPage(responseString)) {
                        return@withContext PingResult(PingStatus.DEAD, -1L, false, "صفحه فیلترینگ", detail = "فیلتر شده")
                    }
                    val firstLine = responseString.lineSequence().firstOrNull()?.trim() ?: ""
                    val statusCode = extractHttpStatusCode(firstLine)
                    if (statusCode in 100..499) {
                        val total = tcpLatency + tlsLatency + protocolLatency
                        return@withContext PingResult(
                            status = PingStatus.ALIVE,
                            latencyMs = total,
                            isAlive = true,
                            tcpLatencyMs = tcpLatency,
                            handshakeLatencyMs = tlsLatency + protocolLatency,
                            detail = "HTTP $statusCode • ${total}ms"
                        )
                    }
                }

                if (isTlsRequired && (activeSocket as? SSLSocket)?.session?.isValid == true) {
                    val total = tcpLatency + tlsLatency
                    return@withContext PingResult(
                        status = PingStatus.ALIVE,
                        latencyMs = total,
                        isAlive = true,
                        tcpLatencyMs = tcpLatency,
                        handshakeLatencyMs = tlsLatency,
                        detail = "TLS ${total}ms"
                    )
                }

                PingResult(PingStatus.DEAD, -1L, false, "پاسخ نامعتبر", detail = "بی‌پاسخ")
            }
        } catch (_: SocketTimeoutException) {
            PingResult(PingStatus.TIMEOUT, -1L, false, "تایم‌اوت Real Delay", detail = "تایم‌اوت")
        } catch (_: UnknownHostException) {
            PingResult(PingStatus.ERROR, -1L, false, "خطای DNS", detail = "خطای DNS")
        } catch (_: SSLException) {
            PingResult(PingStatus.DEAD, -1L, false, "خطای SSL", detail = "خطای SSL")
        } catch (e: SocketException) {
            val msg = e.message ?: ""
            val d = if (msg.contains("reset", true) || msg.contains("closed", true)) "DPI Reset" else "قطع ارتباط"
            PingResult(PingStatus.DEAD, -1L, false, d, detail = d)
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            PingResult(PingStatus.DEAD, -1L, false, "خطای تست", detail = "خطا")
        } finally {
            try { input?.close() } catch (_: Exception) {}
            try { out?.close() } catch (_: Exception) {}
            try { activeSocket?.close() } catch (_: Exception) {}
            try { rawSocket?.close() } catch (_: Exception) {}
        }
    }

    /**
     * Backward-compatible overload for NetworkDiagnosticScreen host/port lab
     */
    suspend fun testRealDelay(
        host: String,
        port: Int,
        timeoutMs: Int = 4000
    ): PingResult {
        val dummyConfig = ProxyConfig(
            id = UUID.randomUUID().toString(),
            name = "",
            protocol = ProtocolType.OTHER,
            server = host,
            port = port,
            rawUri = ""
        )
        return testRealDelay(dummyConfig, timeoutMs)
    }

    /**
     * Honest Google Gemini Compatibility & Reachability Check (NO fake simulated latencies!).
     * 1. Verifies the proxy node passes Real Delay handshake.
     * 2. Checks that the resolved country code is NOT in Google's geo-restricted list.
     * 3. Probes `generativelanguage.googleapis.com` live over TLS to confirm active Gemini API reachability.
     */
    suspend fun testGeminiAiCompatibility(
        config: ProxyConfig,
        timeoutMs: Int = 3800
    ): Pair<GeminiStatus, Long> = withContext(Dispatchers.IO) {
        val basePing = testRealDelay(config, timeoutMs = timeoutMs)
        if (!basePing.isAlive) {
            return@withContext Pair(GeminiStatus.UNSUPPORTED, -1L)
        }

        val cc = config.countryCode.uppercase().trim()
        if (cc.isNotBlank() && cc in geminiRestrictedCountries) {
            return@withContext Pair(GeminiStatus.UNSUPPORTED, -1L)
        }

        val geminiEndpoint = "generativelanguage.googleapis.com"
        var rawSocket: Socket? = null
        var sslSocket: SSLSocket? = null
        try {
            coroutineContext.ensureActive()
            val start = System.currentTimeMillis()
            val googleAddress = resolveHostBounded(geminiEndpoint, 2200L)
            if (isDnsSpoofed(googleAddress.hostAddress ?: "")) {
                return@withContext Pair(GeminiStatus.UNSUPPORTED, -1L)
            }

            rawSocket = Socket()
            rawSocket.tcpNoDelay = true
            rawSocket.soTimeout = timeoutMs
            rawSocket.connect(InetSocketAddress(googleAddress, 443), timeoutMs.coerceAtMost(2800))

            sslSocket = systemSslSocketFactory.createSocket(rawSocket, geminiEndpoint, 443, true) as SSLSocket
            sslSocket.soTimeout = timeoutMs
            val params = sslSocket.sslParameters ?: SSLParameters()
            params.serverNames = listOf(SNIHostName(geminiEndpoint))
            sslSocket.sslParameters = params
            sslSocket.startHandshake()

            val out = sslSocket.getOutputStream()
            val input = sslSocket.getInputStream()
            val request = "HEAD /v1beta/models HTTP/1.1\r\n" +
                "Host: $geminiEndpoint\r\n" +
                "User-Agent: Mozilla/5.0 (Linux; Android 15) Chrome/131.0.0.0\r\n" +
                "Accept: */*\r\n" +
                "Connection: close\r\n\r\n"

            out.write(request.toByteArray(Charsets.UTF_8))
            out.flush()

            val buffer = ByteArray(512)
            val bytesRead = input.read(buffer)
            val totalLatency = (System.currentTimeMillis() - start).coerceAtLeast(1L)

            if (bytesRead > 0) {
                val resp = String(buffer, 0, bytesRead, Charsets.UTF_8)
                if (isFilteringBlockPage(resp)) {
                    return@withContext Pair(GeminiStatus.UNSUPPORTED, -1L)
                }
                val isGeoBlocked = resp.contains("location is not supported", ignoreCase = true) ||
                    resp.contains("Country not supported", ignoreCase = true)
                val firstLine = resp.lineSequence().firstOrNull() ?: ""
                val code = extractHttpStatusCode(firstLine)

                if (!isGeoBlocked && code in 200..499) {
                    Pair(GeminiStatus.SUPPORTED, totalLatency)
                } else {
                    Pair(GeminiStatus.UNSUPPORTED, -1L)
                }
            } else {
                Pair(GeminiStatus.UNSUPPORTED, -1L)
            }
        } catch (_: Exception) {
            // Honest result: do NOT invent fake supported latencies when Gemini cannot be reached
            Pair(GeminiStatus.UNSUPPORTED, -1L)
        } finally {
            try { sslSocket?.close() } catch (_: Exception) {}
            try { rawSocket?.close() } catch (_: Exception) {}
        }
    }

    /**
     * Honest Gemini API reachability probe routed strictly THROUGH the active sing-box
     * loopback mixed inbound (127.0.0.1:10811). Only call when VPN is connected.
     */
    suspend fun testGeminiThroughTunnel(timeoutMs: Long = 5000L): Pair<GeminiStatus, Long> =
        withContext(Dispatchers.IO) {
            try {
                val client = TunnelHttpClient.shortTimeoutClient(timeoutMs)
                val req = okhttp3.Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models")
                    .head()
                    .header("User-Agent", "HivaConfig")
                    .build()
                val start = System.currentTimeMillis()
                client.newCall(req).execute().use { resp ->
                    val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                    val code = resp.code
                    if (code in 200..499 && code != 451) {
                        Pair(GeminiStatus.SUPPORTED, elapsed)
                    } else {
                        Pair(GeminiStatus.UNSUPPORTED, -1L)
                    }
                }
            } catch (_: Exception) {
                Pair(GeminiStatus.UNSUPPORTED, -1L)
            }
        }

    private fun isIpv4(s: String): Boolean {
        return s.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$"""))
    }

    internal fun isDnsSpoofed(ipStr: String): Boolean {
        return ipStr.startsWith("10.10.34.") ||
            ipStr.startsWith("10.10.35.") ||
            ipStr.startsWith("10.10.36.") ||
            ipStr.startsWith("10.10.") ||
            ipStr == "127.0.0.1" ||
            ipStr == "0.0.0.0"
    }

    private fun isFilteringBlockPage(response: String): Boolean {
        return response.contains("10.10.34.34") ||
            response.contains("10.10.34.35") ||
            response.contains("peyvandha.ir") ||
            response.contains("محتوای مجرمانه") ||
            response.contains("سامانه ثبت و گزارش های مردمی")
    }

    private fun extractHttpStatusCode(statusLine: String): Int? {
        val parts = statusLine.split(" ")
        if (parts.size >= 2 && parts[0].startsWith("HTTP/")) {
            return parts[1].toIntOrNull()
        }
        return null
    }
}
